package com.vinnot.wine.application.command.handler;

import com.vinnot.shared.infrastructure.effects.DurableEffectWorker;
import com.vinnot.shared.infrastructure.storage.TransactionalFileStorageAdapter;
import com.vinnot.wine.application.command.model.SubmitWineCommand;
import com.vinnot.wine.application.port.in.SubmitWineUseCase;
import com.vinnot.wine.application.port.out.WineContributionPointsPort;
import com.vinnot.wine.application.port.out.WineLabelRecognitionPort;
import com.vinnot.wine.application.port.out.WineSubmissionModerationPort;
import com.vinnot.wine.application.query.response.WineSubmissionResponse;
import com.vinnot.wine.domain.model.ExtractedWineLabel;
import com.vinnot.wine.domain.model.WineContentSafetyReview;
import com.vinnot.wine.domain.model.WineSubmissionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

/**
 * A photo submission whose catalog publication is rejected (its country cannot be resolved) is held for review
 * with a quarantined label. The AI checks and uploads run outside the submission transaction, so the outbox worker
 * may drain at any moment; cleaning up after the rejected publication must never remove the quarantined label
 * uploaded next (#556).
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
            "ai.provider=mock",
            "ai.enabled=false",
            "ai.spending.paid-calls-enabled=false",
            "app.auth.email.provider=log",
            "app.storage.provider=local",
            "app.security.rate-limit.enabled=false",
            "app.observability.snapshot.enabled=false",
            "app.effects.poll-ms=3600000"
        })
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class SubmitWineQuarantinedLabelPostgresIntegrationTest {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");
    private static final Path UPLOADS = temporaryUploads();

    @Autowired
    private SubmitWineUseCase submitWine;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private DurableEffectWorker effectWorker;
    @MockitoBean
    private WineLabelRecognitionPort recognition;
    @MockitoBean
    private WineSubmissionModerationPort moderation;
    @MockitoBean
    private WineContributionPointsPort points;
    @MockitoSpyBean
    private TransactionalFileStorageAdapter storage;

    private UUID userId;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("jwt.secret", () -> UUID.randomUUID() + "" + UUID.randomUUID());
        registry.add("app.uploads.avatar-dir", () -> UPLOADS.resolve("avatars").toString());
        registry.add("app.uploads.wine-label-dir", () -> UPLOADS.resolve("wine-labels").toString());
        registry.add("app.uploads.wine-label-quarantine-dir", () -> UPLOADS.resolve("quarantine").toString());
    }

    @BeforeEach
    void createSubmitter() {
        userId = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO users (id, username, email, password, first_name, last_name, "
                + "email_verified) VALUES (?, ?, ?, 'x', 'Quarantine', 'Submitter', true)",
                userId, userId.toString(), userId + "@submitter.test");
    }

    @Test
    void rejectedPublicationKeepsTheQuarantinedLabelWhileTheOutboxDrains() throws IOException {
        String winery = "Bodega Atlantida";
        String wine = "Profundo Azul";
        when(recognition.recognize(any(), any())).thenReturn(new ExtractedWineLabel(winery, wine, "Malbec", 2020,
                "RED", null, null, null, 0.95, wine, "label", true, List.of(wine)));
        when(moderation.reviewSafety(any(), any(), any())).thenReturn(new WineContentSafetyReview(true, true, null));
        doAnswer(invocation -> {
            Object url = invocation.callRealMethod();
            // The outbox worker runs on its own thread; here it drains right after the quarantine upload.
            Thread drainer = Thread.ofPlatform().start(effectWorker::drain);
            drainer.join();
            return url;
        }).when(storage).storeQuarantinedWineLabel(any(InputStream.class), any(), any(), anyLong(), any());

        WineSubmissionResponse response = submitWine.execute(new SubmitWineCommand(userId, wine, winery, "RED",
                2020, List.of("Malbec"), "Atlantis", null, new BigDecimal("13.5"), null, png(), "image/png",
                "label.png"));
        effectWorker.drain();

        assertThat(response.status()).isEqualTo(WineSubmissionStatus.NEEDS_REVIEW);
        Map<String, Object> submission = jdbcTemplate.queryForMap(
                "SELECT id, status, image_quarantined FROM wine_submissions WHERE wine_name = ?", wine);
        assertThat(submission.get("status")).isEqualTo("NEEDS_REVIEW");
        assertThat(submission.get("image_quarantined")).isEqualTo(true);
        UUID submissionId = (UUID) submission.get("id");
        assertThat(labelFiles("quarantine", submissionId)).isEqualTo(1);
        assertThat(labelFiles("wine-labels", submissionId)).isZero();
        Mockito.verify(storage, Mockito.never()).deleteWineLabel(submissionId);
    }

    private static long labelFiles(String directory, UUID submissionId) throws IOException {
        Path path = UPLOADS.resolve(directory);
        if (!Files.exists(path)) {
            return 0;
        }
        try (var files = Files.list(path)) {
            return files.filter(file -> file.getFileName().toString()
                    .startsWith("wine_label_" + submissionId + ".")).count();
        }
    }

    private static byte[] png() {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < 64; x++) {
            for (int y = 0; y < 64; y++) {
                image.setRGB(x, y, (x * 4) << 16 | (y * 4) << 8 | 90);
            }
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException unwritable) {
            throw new UncheckedIOException(unwritable);
        }
    }

    private static Path temporaryUploads() {
        try {
            return Files.createTempDirectory("submission-quarantine-uploads");
        } catch (IOException unavailable) {
            throw new UncheckedIOException(unavailable);
        }
    }
}
