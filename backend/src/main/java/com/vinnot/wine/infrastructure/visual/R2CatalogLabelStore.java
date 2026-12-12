package com.vinnot.wine.infrastructure.visual;

import com.vinnot.shared.application.exception.ExternalServiceUnavailableException;
import com.vinnot.shared.infrastructure.config.R2StorageConfiguration;
import com.vinnot.shared.infrastructure.storage.R2OperationBudget;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.Optional;

/**
 * Reads public catalog label images straight from the R2 bucket behind the catalog CDN, with a read-only key for that
 * bucket alone. Bulk work such as the visual index backfill then never spends the CDN Worker's daily request limit,
 * which every image in the app shares. Disabled (callers keep using the CDN) until the key is configured.
 */
@Component
public class R2CatalogLabelStore {

    private static final Logger LOGGER = LoggerFactory.getLogger(R2CatalogLabelStore.class);

    private final R2OperationBudget budget;
    private final String bucket;
    private final S3Client client;
    private static final Duration ERROR_WARNING_INTERVAL = Duration.ofHours(1);

    private volatile YearMonth warnedLimit;
    private volatile Instant warnedErrorAt = Instant.MIN;

    @Autowired
    public R2CatalogLabelStore(R2OperationBudget budget,
            @Value("${app.wine-label.visual-index.catalog-store.account-id:}") String account,
            @Value("${app.wine-label.visual-index.catalog-store.bucket:vinnot-catalog-images}") String bucket,
            @Value("${app.wine-label.visual-index.catalog-store.access-key-id:}") String access,
            @Value("${app.wine-label.visual-index.catalog-store.secret-access-key:}") String secret) {
        this(budget, bucket, R2StorageConfiguration.hasCredentials(account, access, secret) && !bucket.isBlank()
                ? R2StorageConfiguration.client(account, access, secret) : null);
        if (!enabled() && !(access.isBlank() && secret.isBlank())) {
            LOGGER.warn("Catalog label store disabled: its R2 account, bucket or key is incomplete");
        }
    }

    R2CatalogLabelStore(R2OperationBudget budget, String bucket, S3Client client) {
        this.budget = budget;
        this.bucket = bucket;
        this.client = client;
    }

    public boolean enabled() {
        return Objects.nonNull(client);
    }

    /**
     * The object's first {@code maxBytes + 1} bytes, or empty when it does not exist, is larger than {@code maxBytes}
     * or this month's catalog read allowance is spent. Each call reserves one catalog read before contacting R2.
     */
    public Optional<byte[]> read(String key, int maxBytes) throws IOException {
        if (!enabled()) {
            return Optional.empty();
        }
        try {
            budget.reserveCatalogRead();
        } catch (ExternalServiceUnavailableException exception) {
            warnLimitOncePerMonth();
            return Optional.empty();
        }
        try (ResponseInputStream<GetObjectResponse> object = client.getObject(
                GetObjectRequest.builder().bucket(bucket).key(key).build())) {
            Long length = object.response().contentLength();
            if (Objects.nonNull(length) && length > maxBytes) {
                object.abort();
                return Optional.empty();
            }
            return Optional.of(object.readNBytes(maxBytes + 1));
        } catch (NoSuchKeyException exception) {
            return Optional.empty();
        } catch (S3Exception exception) {
            warnErrorOncePerHour(exception.statusCode());
            return Optional.empty();
        }
    }

    /** A wrong, revoked or under-scoped key would otherwise leave the backfill embedding nothing without a trace. */
    private void warnErrorOncePerHour(int status) {
        Instant now = Instant.now();
        if (now.isAfter(warnedErrorAt.plus(ERROR_WARNING_INTERVAL))) {
            warnedErrorAt = now;
            LOGGER.warn("Catalog label store read failed: R2 answered HTTP {}", status);
        }
    }

    private void warnLimitOncePerMonth() {
        YearMonth month = YearMonth.from(LocalDate.now(ZoneOffset.UTC));
        if (!month.equals(warnedLimit)) {
            warnedLimit = month;
            LOGGER.warn("Catalog label reads paused until next month: the monthly R2 catalog read allowance is spent");
        }
    }

    @PreDestroy
    void close() {
        if (enabled()) {
            client.close();
        }
    }
}
