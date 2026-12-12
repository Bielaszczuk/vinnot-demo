package com.vinnot.shared.infrastructure.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Defaults the base configuration applies when an environment variable is not set. */
class ApplicationYamlDefaultsTest {

    @Test
    void capsAiSpendingAtTwoDollarsADayUnlessTheEnvironmentOverridesIt() throws IOException {
        assertThat(baseConfiguration(Map.of()).getProperty("ai.spending.daily-limit-usd", BigDecimal.class))
                .isEqualByComparingTo("2");
        assertThat(baseConfiguration(Map.of()).getProperty("ai.spending.monthly-limit-usd", BigDecimal.class))
                .isEqualByComparingTo("10");
        assertThat(baseConfiguration(Map.of("AI_DAILY_LIMIT_USD", "0"))
                .getProperty("ai.spending.daily-limit-usd", BigDecimal.class))
                .isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void pointsWebLinksAtTheLocalViteDevServerPortByDefault() throws IOException {
        assertThat(baseConfiguration(Map.of()).getProperty("app.auth.frontend-base-url"))
                .isEqualTo("http://localhost:3000");
        assertThat(baseConfiguration(Map.of("APP_AUTH_FRONTEND_BASE_URL", "https://vinnot.com"))
                .getProperty("app.auth.frontend-base-url"))
                .isEqualTo("https://vinnot.com");
    }

    private static StandardEnvironment baseConfiguration(Map<String, Object> environmentVariables) throws IOException {
        var environment = new StandardEnvironment();
        var sources = environment.getPropertySources();
        sources.remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        sources.remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
        sources.addFirst(new MapPropertySource("environment-variables", environmentVariables));
        new YamlPropertySourceLoader().load("application", new ClassPathResource("application.yml"))
                .forEach(sources::addLast);
        return environment;
    }
}
