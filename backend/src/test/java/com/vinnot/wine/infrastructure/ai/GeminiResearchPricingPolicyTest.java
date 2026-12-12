package com.vinnot.wine.infrastructure.ai;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GeminiResearchPricingPolicyTest {

    private final ObjectMapper json = JsonMapper.builder().build();
    private final GeminiResearchPricingPolicy pricing = new GeminiResearchPricingPolicy(new BigDecimal("0.50"),
            new BigDecimal("3.00"), new BigDecimal("0.014"), 32000);

    @Test
    void reservesTheWholeInputBoundEveryOutputTokenAndTheGroundedFee() {
        // 32,000 x 0.50 + 8,192 x 3.00 per million, plus USD 0.014 for the grounded request.
        assertThat(pricing.maximumCost(8192)).isEqualByComparingTo("0.054576");
        assertThatThrownBy(() -> pricing.maximumCost(0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void chargesPromptToolThinkingAndAnswerTokensPlusTheGroundedFee() {
        var usage = json.readTree("{\"promptTokenCount\": 1000, \"toolUsePromptTokenCount\": 200, "
                + "\"candidatesTokenCount\": 300, \"thoughtsTokenCount\": 500}");

        // (1,200 x 0.50 + 800 x 3.00) per million + 0.014
        assertThat(pricing.observedCost(usage)).hasValueSatisfying(cost -> assertThat(cost).isEqualByComparingTo("0.017"));
    }

    @Test
    void unknownUsageIsNoObservedCost() {
        assertThat(pricing.observedCost(json.readTree("{}"))).isEmpty();
        assertThat(pricing.observedCost(json.readTree("{\"promptTokenCount\": \"many\"}"))).isEmpty();
        assertThat(pricing.observedCost(json.readTree("{\"promptTokenCount\": 10, \"thoughtsTokenCount\": -1}")))
                .isEmpty();
        assertThat(pricing.observedCost(json.readTree("{\"promptTokenCount\": 10, \"candidatesTokenCount\": 1.5}")))
                .isEmpty();
    }

    @Test
    void refusesUnpricedConfiguration() {
        assertThatThrownBy(() -> new GeminiResearchPricingPolicy(BigDecimal.ZERO, BigDecimal.ONE, BigDecimal.ZERO, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new GeminiResearchPricingPolicy(BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new GeminiResearchPricingPolicy(BigDecimal.ONE, BigDecimal.ONE, new BigDecimal("-1"), 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new GeminiResearchPricingPolicy(BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ZERO, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
