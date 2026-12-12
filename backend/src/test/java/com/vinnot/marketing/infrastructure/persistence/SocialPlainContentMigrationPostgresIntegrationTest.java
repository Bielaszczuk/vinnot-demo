package com.vinnot.marketing.infrastructure.persistence;

import com.vinnot.marketing.domain.model.ContentPillar;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * #556 S59b (V94): the pillar briefs ask for one everyday question per post, plain words, every term defined on its own
 * slide and no institutional filler; the wine day is only the hook for the grape or style. The briefs that already read
 * plainly (pairing, humour, app feature) stay as they were, and running the migration again changes nothing.
 */
@Testcontainers(disabledWithoutDocker = true)
class SocialPlainContentMigrationPostgresIntegrationTest {
    @Container static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    static final List<String> REWRITTEN = List.of("WINE_DAY", "CURIOUS_FACT", "EDUCATION", "MYTH_VS_REALITY", "QUIZ",
            "GRAPE_OF_MONTH", "TERROIR", "WINEMAKING", "HISTORY", "REGION", "TASTING", "SERVICE");
    static final List<String> UNCHANGED = List.of("PAIRING", "HUMOR", "APP_FEATURE");
    static final List<String> STREET_FOOD = List.of("empanada", "pizza", "choripán", "asado", "alfajor", "hamburgues", "helado");
    static final List<String> VOSEO = List.of("Celebrá", "Contá", "Explicá", "Invitá", "Alterná", " vos ");
    static final String BRIEFS = "SELECT code, brief, brief_en FROM content_pillars ORDER BY code";

    private static JdbcTemplate jdbc;
    private static Map<String, Map<String, Object>> before;
    private static Map<String, ContentPillar> after;

    @BeforeAll
    static void migrateFromV93() {
        var dataSource = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").target("93").load().migrate();
        jdbc = new JdbcTemplate(dataSource);
        before = jdbc.queryForList(BRIEFS).stream().collect(Collectors.toMap(row -> (String) row.get("code"), row -> row));
        Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").target("94").load().migrate();
        after = new JdbcContentPillarCatalog(jdbc).all().stream().collect(Collectors.toMap(ContentPillar::code, pillar -> pillar));
    }

    @Test
    void everyRewrittenBriefAsksForPlainWordsOneIdeaPerSlideAndTermsDefinedOnTheirSlide() {
        for (String code : REWRITTEN) {
            ContentPillar pillar = after.get(code);
            assertThat(pillar.brief()).as(code).isNotEqualTo(before.get(code).get("brief")).contains("palabras simples")
                    .containsAnyOf("Una idea por slide", "una idea por slide", "Un dato por slide", "Un mito por publicación y una idea");
            assertThat(pillar.briefEn()).as(code).isNotEqualTo(before.get(code).get("brief_en")).contains("plain words")
                    .containsAnyOf("One idea per slide", "one idea per slide", "One fact per slide", "One myth per post and one idea");
            for (String food : STREET_FOOD) {
                assertThat(pillar.brief().toLowerCase()).as(code).doesNotContain(food);
            }
            for (String regional : VOSEO) {
                assertThat(pillar.brief()).as(code).doesNotContain(regional);
            }
        }
        assertThat(after.get("EDUCATION").brief()).contains("se define en el mismo slide");
        assertThat(after.get("EDUCATION").briefEn()).contains("defined on the same slide", "what is terroir?");
    }

    @Test
    void theWineDayIsOnlyTheHookAndNobodyIsToldWhoPromotesIt() {
        ContentPillar wineDay = after.get("WINE_DAY");
        assertThat(wineDay.brief()).contains("solo la excusa", "la cepa o del estilo", "No cuentes quién creó o impulsa el día")
                .doesNotContain("quién lo impulsa, desde cuándo");
        assertThat(wineDay.briefEn()).contains("only the hook", "the grape or style", "Do not tell who created or promotes the day")
                .doesNotContain("who promotes it, since when");
    }

    @Test
    void theQuizAndTheFactsStopAskingForConnoisseurKnowledgeOrNameLists() {
        assertThat(after.get("QUIZ").brief()).doesNotContain("conocedor").contains("aunque no sea experto");
        assertThat(after.get("QUIZ").briefEn()).doesNotContain("connoisseur").contains("without being an expert");
        assertThat(after.get("CURIOUS_FACT").briefEn()).doesNotContain("specific name").contains("No generalities, lists of proper names");
        assertThat(after.get("REGION").briefEn()).doesNotContain("reference producer").contains("no lists of producers");
    }

    @Test
    void theBriefsThatAlreadyReadPlainlyStayAndTheRotationIsUntouched() {
        for (String code : UNCHANGED) {
            assertThat(after.get(code).brief()).as(code).isEqualTo(before.get(code).get("brief"));
            assertThat(after.get(code).briefEn()).as(code).isEqualTo(before.get(code).get("brief_en"));
        }
        assertThat(after.keySet()).isEqualTo(before.keySet());
        assertThat(after.get("HUMOR").active()).isFalse();
    }

    @Test
    void runningTheMigrationAgainChangesNothing() throws IOException {
        List<Map<String, Object>> briefs = jdbc.queryForList(BRIEFS);

        jdbc.execute(new ClassPathResource("db/migration/V94__plain_social_content.sql").getContentAsString(StandardCharsets.UTF_8));

        assertThat(jdbc.queryForList(BRIEFS)).isEqualTo(briefs);
    }
}
