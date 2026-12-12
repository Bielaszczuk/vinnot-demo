package com.vinnot.wine.domain.valueobject;

import com.vinnot.shared.domain.exception.DomainException;
import com.vinnot.wine.domain.valueobject.GrapeComposition.Share;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GrapeCompositionTest {

    @Test
    void ordersTheGrapesByShareWithUnknownSharesLast() {
        GrapeComposition composition = GrapeComposition.of(List.of(new Share(" Pinot Noir ", 30),
                new Share("Malbec", null), new Share("Merlot", 70)));

        assertThat(composition.grapes()).containsExactly("Merlot", "Pinot Noir", "Malbec");
        assertThat(composition.shares()).containsExactly(new Share("Merlot", 70), new Share("Pinot Noir", 30),
                new Share("Malbec", null));
        assertThat(composition.hasPercentages()).isTrue();
        assertThat(composition.describe()).isEqualTo("70% Merlot, 30% Pinot Noir, Malbec");
    }

    @Test
    void namesOnlyCompositionsKeepTheirOrderAndDescribeTheNames() {
        GrapeComposition composition = GrapeComposition.ofNames(List.of("Malbec", "Cabernet Franc"));

        assertThat(composition.grapes()).containsExactly("Malbec", "Cabernet Franc");
        assertThat(composition.hasPercentages()).isFalse();
        assertThat(composition.describe()).isEqualTo("Malbec, Cabernet Franc");
        assertThat(composition.size()).isEqualTo(2);
    }

    @Test
    void dropsTheSharesButKeepsTheOrder() {
        GrapeComposition composition = GrapeComposition.of(List.of(new Share("Merlot", 70),
                new Share("Pinot Noir", 30)));

        assertThat(composition.withoutPercentages().shares()).containsExactly(new Share("Merlot", null),
                new Share("Pinot Noir", null));
        assertThat(composition).isEqualTo(GrapeComposition.of(List.of(new Share("Merlot", 70),
                new Share("Pinot Noir", 30)))).hasSameHashCodeAs(GrapeComposition.of(List.of(
                new Share("Merlot", 70), new Share("Pinot Noir", 30))));
    }

    @Test
    void acceptsATotalOfExactlyOneHundred() {
        assertThat(GrapeComposition.of(List.of(new Share("Merlot", 100))).shares())
                .containsExactly(new Share("Merlot", 100));
    }

    @Test
    void rejectsInvalidCompositions() {
        assertInvalid(null);
        assertInvalid(List.of());
        assertInvalid(Arrays.asList(new Share("Merlot", 50), null));
        assertInvalid(List.of(new Share(" ", 10)));
        assertInvalid(List.of(new Share(null, 10)));
        assertInvalid(List.of(new Share("x".repeat(101), 10)));
        assertInvalid(List.of(new Share("Merlot", 0)));
        assertInvalid(List.of(new Share("Merlot", 101)));
        assertInvalid(List.of(new Share("Merlot", 70), new Share("Malbec", 31)));
        assertInvalid(List.of(new Share("Merlot", 70), new Share(" merlót ", null)));
        List<Share> tooMany = new ArrayList<>();
        for (int i = 0; i <= GrapeComposition.MAX_GRAPES; i++) {
            tooMany.add(new Share("Grape " + i, null));
        }
        assertInvalid(tooMany);
    }

    private static void assertInvalid(List<Share> shares) {
        assertThatThrownBy(() -> GrapeComposition.of(shares))
                .isInstanceOf(DomainException.class)
                .extracting("code").isEqualTo(GrapeComposition.INVALID);
    }
}
