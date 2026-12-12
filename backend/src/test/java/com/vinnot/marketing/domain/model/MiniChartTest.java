package com.vinnot.marketing.domain.model;

import com.vinnot.marketing.domain.exception.InvalidPostCopyException;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The mini-chart of a content slide and the slide layouts (#556 S59e). */
class MiniChartTest {

    @Test
    void aChartHoldsOneToFiveRowsOfOneToFiveWithShortLabels() {
        MiniChart chart = new MiniChart(MiniChart.Kind.DOTS, " ", null, List.of(new MiniChart.Row(" Cuerpo ", 3), new MiniChart.Row("Acidez", 5)));
        assertThat(chart.from()).isNull();
        assertThat(chart.rows().get(0).label()).isEqualTo("Cuerpo");
        assertThat(chart.single()).isTrue();
        assertThat(chart.compares()).isFalse();
        assertThat(new MiniChart(MiniChart.Kind.BARS, null, null, List.of(new MiniChart.Row("Agua", 1, 5))).compares()).isTrue();

        assertThatThrownBy(() -> new MiniChart(null, null, null, List.of(new MiniChart.Row("a", 1))))
                .isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("kind");
        assertThatThrownBy(() -> new MiniChart(MiniChart.Kind.DOTS, null, null, List.of())).isInstanceOf(InvalidPostCopyException.class);
        assertThatThrownBy(() -> new MiniChart(MiniChart.Kind.DOTS, null, null, null)).isInstanceOf(InvalidPostCopyException.class);
        assertThatThrownBy(() -> new MiniChart(MiniChart.Kind.DOTS, null, null, List.of(new MiniChart.Row("a", 1), new MiniChart.Row("b", 1),
                new MiniChart.Row("c", 1), new MiniChart.Row("d", 1), new MiniChart.Row("e", 1), new MiniChart.Row("f", 1))))
                .isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("1 to 5");
        assertThatThrownBy(() -> new MiniChart.Row("a", 0)).isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("1 to 5");
        assertThatThrownBy(() -> new MiniChart.Row("a", 6)).isInstanceOf(InvalidPostCopyException.class);
        assertThatThrownBy(() -> new MiniChart.Row("a", 3, 6)).isInstanceOf(InvalidPostCopyException.class);
        assertThatThrownBy(() -> new MiniChart.Row(" ", 3)).isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("label");
        assertThatThrownBy(() -> new MiniChart.Row("x".repeat(25), 3)).isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("24");
        assertThat(new MiniChart.Row("x".repeat(24), 3).label()).hasSize(24);
    }

    @Test
    void aMissingRowIsInvalidCopy() {
        List<MiniChart.Row> rows = new ArrayList<>();
        rows.add(new MiniChart.Row("Cuerpo", 3));
        rows.add(null);
        assertThatThrownBy(() -> new MiniChart(MiniChart.Kind.DOTS, null, null, rows))
                .isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("chart rows");
    }

    @Test
    void aScaleNeedsBothEnds() {
        assertThat(new MiniChart(MiniChart.Kind.SCALE, "Ligero", "Intenso", List.of(new MiniChart.Row("Malbec", 4))).to()).isEqualTo("Intenso");
        assertThatThrownBy(() -> new MiniChart(MiniChart.Kind.SCALE, "Ligero", null, List.of(new MiniChart.Row("Malbec", 4))))
                .isInstanceOf(InvalidPostCopyException.class).hasMessageContaining("chart to");
        assertThatThrownBy(() -> new MiniChart(MiniChart.Kind.SCALE, "x".repeat(25), "y", List.of(new MiniChart.Row("Malbec", 4))))
                .isInstanceOf(InvalidPostCopyException.class);
    }

    @Test
    void kindsAndLayoutsAreReadIgnoringCase() {
        assertThat(MiniChart.Kind.fromName(" scale ")).isEqualTo(MiniChart.Kind.SCALE);
        assertThat(MiniChart.Kind.find("pie")).isEmpty();
        assertThatThrownBy(() -> MiniChart.Kind.fromName(null)).isInstanceOf(InvalidPostCopyException.class);
        assertThat(SlideLayout.fromName("versus")).isEqualTo(SlideLayout.VERSUS);
        assertThat(SlideLayout.fromName(" ")).isNull();
        assertThat(SlideLayout.find("grid")).isEmpty();
        assertThat(SlideLayout.find(null)).isEmpty();
        assertThatThrownBy(() -> SlideLayout.fromName("grid")).isInstanceOf(InvalidPostCopyException.class)
                .hasMessageContaining("unknown slide layout grid");
    }
}
