package com.vinnot.marketing.infrastructure.persistence;

import com.vinnot.marketing.domain.model.GenerationInfo;
import com.vinnot.marketing.domain.model.MiniChart;
import com.vinnot.marketing.domain.model.PostCopies;
import com.vinnot.marketing.domain.model.PostCopy;
import com.vinnot.marketing.domain.model.PostLanguage;
import com.vinnot.marketing.domain.model.SlideLayout;
import com.vinnot.marketing.domain.model.SocialPost;
import com.vinnot.marketing.domain.model.SpotKey;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.ObjectMapper;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * #556 S59e: slide designs in the stored copy. A row written before designs existed still reads, keeps its media hash and
 * is written back without new keys; a designed slide round trips with only the keys it uses; a stored design the domain no
 * longer accepts never makes the post unreadable.
 */
@Testcontainers(disabledWithoutDocker = true)
class SocialSlideDesignPostgresIntegrationTest {
    @Container static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");
    private static final Instant NOW = Instant.parse("2026-11-02T12:00:00Z").truncatedTo(ChronoUnit.SECONDS);
    private static final Instant SLOT = Instant.parse("2026-11-07T22:00:00Z");
    private static final List<String> TAGS = List.of("#vinnot", "#merlot", "#vino", "#tinto", "#copa");
    /** A Spanish copy exactly as #492 to #556 SOC2 stored it: slides with title and body only. */
    private static final String OLD_COPY = """
            {"es": {"hook": "Merlot, el tinto amable", "slides": [{"title": "Suave", "body": "Taninos redondos."},
              {"title": "Origen", "body": "Burdeos."}, {"title": "Hoy", "body": "Brinda."}],
              "caption": "Hoy es el día del Merlot.\\n\\nBeber con moderación. Prohibida su venta a menores de 18 años.",
              "hashtags": ["#vinnot", "#merlot", "#vino", "#tinto", "#copa"], "altText": "Copa de vino tinto",
              "cta": "¿Cuál fue tu primer Merlot?", "illustration": "a bunch of Merlot grapes"}}
            """;
    private static JdbcTemplate jdbc;
    private static JdbcSocialPostRepository posts;

    @BeforeAll
    static void migrate() {
        var dataSource = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").load().migrate();
        jdbc = new JdbcTemplate(dataSource);
        posts = new JdbcSocialPostRepository(jdbc, new ObjectMapper());
    }

    @BeforeEach
    void clean() {
        jdbc.update("DELETE FROM social_posts");
    }

    @Test
    void aRowStoredBeforeSlideDesignsReadsAsPlainSlidesKeepsItsMediaHashAndIsWrittenBackWithoutNewKeys() {
        UUID id = insert(OLD_COPY);

        SocialPost stored = posts.findById(id).orElseThrow();

        PostCopy copy = stored.copies().es();
        assertThat(stored.copies().en()).isNull();
        assertThat(copy.slides()).containsExactly(new PostCopy.Slide("Suave", "Taninos redondos."), new PostCopy.Slide("Origen", "Burdeos."),
                new PostCopy.Slide("Hoy", "Brinda."));
        assertThat(copy.slides()).noneMatch(PostCopy.Slide::designed);
        assertThat(copy.illustration()).isEqualTo("a bunch of Merlot grapes");
        assertThat(copy.mediaHash()).as("the hash its rendered slides were stored under")
                .isEqualTo("dfb315ecf7bda8146c72cd668cd9da8aab1276ab4b6e03172ec4437db7c2c282");

        posts.save(stored);

        assertThat(jdbc.queryForObject("SELECT copy = CAST(? AS jsonb) FROM social_posts WHERE id = ?", Boolean.class, OLD_COPY, id))
                .as("saving it back loses nothing and adds nothing").isTrue();
        assertThat(posts.findById(id).orElseThrow().copies()).isEqualTo(stored.copies());
    }

    @Test
    void aDesignedSlideRoundTripsAndStoresOnlyTheKeysItUses() {
        MiniChart scale = new MiniChart(MiniChart.Kind.SCALE, "Ligero", "Intenso", List.of(new MiniChart.Row("Merlot", 3)));
        MiniChart compared = new MiniChart(MiniChart.Kind.BARS, null, null, List.of(new MiniChart.Row("Cuerpo", 3, 5)));
        PostCopy designed = PostCopy.of(PostLanguage.ES, "Merlot, el tinto amable", List.of(
                new PostCopy.Slide("El suelo", "guarda el agua.", SlideLayout.SPOT, SpotKey.SOIL_CLAY, null, null),
                new PostCopy.Slide("El Merlot", "cuerpo medio.", SlideLayout.CHART, null, null, scale),
                new PostCopy.Slide("Merlot vs Cabernet", "otro cuerpo.", SlideLayout.VERSUS, SpotKey.GRAPE_MERLOT,
                        SpotKey.GRAPE_CABERNET_SAUVIGNON, compared),
                new PostCopy.Slide("Hoy", "Brinda.")), "Hoy es el día del Merlot.", TAGS, "Copa de vino tinto", "¿Cuál fue tu primer Merlot?");
        SocialPost post = SocialPost.planned(UUID.randomUUID(), SLOT, "WINE_DAY", "MERLOT", NOW);
        PostCopy english = PostCopy.of(PostLanguage.EN, "Merlot, the gentle red", List.of(new PostCopy.Slide("Smooth", "Round tannins."),
                new PostCopy.Slide("Origin", "Bordeaux."), new PostCopy.Slide("Today", "Cheers.")), "Today is Merlot day.", TAGS, "A glass",
                "What was your first Merlot?");
        post.copyGenerated(new PostCopies(designed, english), GenerationInfo.none().succeeded("mock", "mock", true, null, List.of(), NOW), NOW);

        posts.save(post);

        assertThat(posts.findById(post.id()).orElseThrow().copies()).isEqualTo(new PostCopies(designed, english));
        assertThat(slide(post.id(), 0)).isEqualTo("{\"body\": \"guarda el agua.\", \"spot\": \"soil-clay\", \"title\": \"El suelo\", "
                + "\"layout\": \"SPOT\"}");
        assertThat(slide(post.id(), 1)).isEqualTo("{\"body\": \"cuerpo medio.\", \"chart\": {\"to\": \"Intenso\", \"from\": \"Ligero\", "
                + "\"kind\": \"SCALE\", \"rows\": [{\"label\": \"Merlot\", \"value\": 3}]}, \"title\": \"El Merlot\", \"layout\": \"CHART\"}");
        assertThat(slide(post.id(), 2)).contains("\"versusSpot\": \"grape-cabernet-sauvignon\"", "\"versus\": 5", "\"kind\": \"BARS\"")
                .doesNotContain("\"from\"");
        assertThat(slide(post.id(), 3)).isEqualTo("{\"body\": \"Brinda.\", \"title\": \"Hoy\"}");
    }

    @Test
    void aStoredDesignTheCatalogOrTheRulesNoLongerAcceptNeverMakesThePostUnreadable() {
        UUID id = insert("""
                {"es": {"hook": "Hola", "slides": [
                  {"title": "Uno", "body": "a", "layout": "SPOT", "spot": "food-pizza"},
                  {"title": "Dos", "body": "b", "layout": "CHART"},
                  {"title": "Tres", "body": "c", "layout": "MOSAIC", "spot": "rain"},
                  {"title": "Cuatro", "body": "d", "layout": "CHART", "chart": {"kind": "DOTS", "rows": [{"label": "Cuerpo", "value": "x"}]}}],
                  "caption": "Texto", "hashtags": ["#vinnot", "#a", "#b", "#c", "#d"], "altText": "Alt", "cta": "¿Y tú?"}}
                """);

        assertThat(posts.findById(id).orElseThrow().copies().es().slides()).containsExactly(
                new PostCopy.Slide("Uno", "a", SlideLayout.SPOT, null, null, null), new PostCopy.Slide("Dos", "b"),
                new PostCopy.Slide("Tres", "c"), new PostCopy.Slide("Cuatro", "d"));
    }

    private static String slide(UUID id, int index) {
        return jdbc.queryForObject("SELECT (copy -> 'es' -> 'slides' -> ?)::text FROM social_posts WHERE id = ?", String.class, index, id);
    }

    private static UUID insert(String copy) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO social_posts (id, status, scheduled_for, pillar_code, copy, generation, created_at, updated_at)
                VALUES (?, 'PENDING_APPROVAL', ?, 'CURIOUS_FACT', CAST(? AS jsonb), CAST('{"attempts": 1}' AS jsonb), ?, ?)
                """, id, Timestamp.from(SLOT), copy, Timestamp.from(NOW), Timestamp.from(NOW));
        return id;
    }
}
