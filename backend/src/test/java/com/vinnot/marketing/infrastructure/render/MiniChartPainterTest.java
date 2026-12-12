package com.vinnot.marketing.infrastructure.render;

import com.vinnot.marketing.domain.model.MiniChart;
import com.vinnot.marketing.infrastructure.render.MiniChartPainter.Mark;
import com.vinnot.marketing.infrastructure.render.MiniChartPainter.Plan;
import com.vinnot.marketing.infrastructure.render.MiniChartPainter.Side;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.Comparator;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** #556 S59e: the mini chart of a slide draws exactly its values, in order, inside its box. */
class MiniChartPainterTest {
    private static final float WIDTH = 860f;
    private static final MiniChartPainter PAINTER = new MiniChartPainter(SlideFonts.bundled());

    @Test
    void dotsFillOneDotPerPointOfEachRowFromTheLeftAndKeepTheRowsInOrder() {
        MiniChart chart = new MiniChart(MiniChart.Kind.DOTS, null, null,
                List.of(new MiniChart.Row("Cuerpo", 3), new MiniChart.Row("Taninos", 1), new MiniChart.Row("Acidez", 5)));

        Plan plan = PAINTER.plan(chart, WIDTH, 260f);

        assertThat(plan.filled(0, Side.SINGLE)).isEqualTo(3);
        assertThat(plan.filled(1, Side.SINGLE)).isEqualTo(1);
        assertThat(plan.filled(2, Side.SINGLE)).isEqualTo(5);
        assertThat(plan.marks()).hasSize(15).allMatch(mark -> inside(mark, plan));
        for (int row = 0; row < 3; row++) {
            List<Mark> dots = row(plan, row);
            assertThat(dots).extracting(mark -> mark.shape().getBounds2D().getCenterX()).isSorted();
            int value = chart.rows().get(row).value();
            assertThat(dots.subList(0, value)).allMatch(Mark::filled).allMatch(mark -> mark.color().equals(MiniChartPainter.FIRST_SIDE));
            assertThat(dots.subList(value, dots.size())).noneMatch(Mark::filled);
        }
        assertThat(centreY(row(plan, 0).get(0))).isLessThan(centreY(row(plan, 1).get(0)));
        assertThat(centreY(row(plan, 1).get(0))).isLessThan(centreY(row(plan, 2).get(0)));
    }

    @Test
    void barsFillTheirTrackInProportionToTheValue() {
        MiniChart chart = new MiniChart(MiniChart.Kind.BARS, null, null,
                List.of(new MiniChart.Row("Arcilla", 5), new MiniChart.Row("Caliza", 4), new MiniChart.Row("Granito", 2)));

        Plan plan = PAINTER.plan(chart, WIDTH, 240f);

        List<Mark> fills = plan.marks().stream().filter(Mark::filled).toList();
        List<Mark> tracks = plan.marks().stream().filter(mark -> !mark.filled()).toList();
        assertThat(fills).hasSize(3);
        assertThat(tracks).hasSize(3);
        for (int row = 0; row < 3; row++) {
            Rectangle2D track = tracks.get(row).shape().getBounds2D();
            Rectangle2D fill = fills.get(row).shape().getBounds2D();
            assertThat(fill.getMinX()).isCloseTo(track.getMinX(), within(0.01));
            assertThat(fill.getWidth() / track.getWidth()).isCloseTo(chart.rows().get(row).value() / 5.0, within(0.001));
        }
        assertThat(plan.marks()).allMatch(mark -> inside(mark, plan));
    }

    @Test
    void aScalePlacesOneMarkerPerValueAlongTheLineFromFromToTo() {
        MiniChart chart = new MiniChart(MiniChart.Kind.SCALE, "Liviano", "Intenso", List.of(new MiniChart.Row("Pinot Noir", 1),
                new MiniChart.Row("Malbec", 3), new MiniChart.Row("Merlot", 3), new MiniChart.Row("Cabernet", 5)));

        Plan plan = PAINTER.plan(chart, WIDTH, 220f);

        Rectangle2D line = plan.marks().stream().filter(mark -> !mark.filled()).findFirst().orElseThrow().shape().getBounds2D();
        List<Double> markers = plan.marks().stream().filter(Mark::filled).map(mark -> mark.shape().getBounds2D().getCenterX())
                .toList();
        assertThat(markers).hasSize(3);
        assertThat(markers.get(0)).isCloseTo(line.getMinX(), within(0.01));
        assertThat(markers.get(1)).isCloseTo(line.getCenterX(), within(0.01));
        assertThat(markers.get(2)).isCloseTo(line.getMaxX(), within(0.01));
        assertThat(plan.labels()).extracting(MiniChartPainter.Label::source)
                .containsExactly("Pinot Noir", "Malbec · Merlot", "Cabernet", "Liviano", "Intenso");
        assertThat(plan.labels()).allMatch(label -> label.left() >= 0 && label.left() + label.width() <= WIDTH + 0.01
                && label.top() >= 0 && label.top() + label.text().height() <= plan.height() + 0.01);
    }

    @Test
    void aComparisonIsMirroredWithTheFirstSideToTheLeftAndTheSecondToTheRight() {
        MiniChart chart = new MiniChart(MiniChart.Kind.DOTS, null, null,
                List.of(new MiniChart.Row("Cuerpo", 3, 4), new MiniChart.Row("Taninos", 2, 5)));

        Plan plan = PAINTER.plan(chart, WIDTH, 200f);

        assertThat(plan.filled(0, Side.FIRST)).isEqualTo(3);
        assertThat(plan.filled(0, Side.SECOND)).isEqualTo(4);
        assertThat(plan.filled(1, Side.FIRST)).isEqualTo(2);
        assertThat(plan.filled(1, Side.SECOND)).isEqualTo(5);
        assertThat(plan.marks()).filteredOn(mark -> mark.side() == Side.FIRST)
                .allMatch(mark -> mark.shape().getBounds2D().getMaxX() < WIDTH / 2);
        assertThat(plan.marks()).filteredOn(mark -> mark.side() == Side.SECOND)
                .allMatch(mark -> mark.shape().getBounds2D().getMinX() > WIDTH / 2);
        assertThat(plan.marks()).filteredOn(mark -> mark.filled() && mark.side() == Side.SECOND)
                .allMatch(mark -> mark.color().equals(MiniChartPainter.SECOND_SIDE));
        List<Mark> firstRow = plan.marks().stream().filter(mark -> mark.row() == 0 && mark.side() == Side.FIRST)
                .sorted(Comparator.comparingDouble(mark -> -mark.shape().getBounds2D().getCenterX())).toList();
        assertThat(firstRow.subList(0, 3)).as("the first side fills from the middle outwards").allMatch(Mark::filled);
    }

    @Test
    void rowLabelsShareOneSizeAndFitTheirColumnAtTheLongestLength() {
        MiniChart chart = new MiniChart(MiniChart.Kind.BARS, null, null, List.of(new MiniChart.Row("Veinticuatro caracteres", 5, 1),
                new MiniChart.Row("Acidez", 3, 3), new MiniChart.Row("Alcohol", 2, 4), new MiniChart.Row("Taninos muy firmes acá", 4, 2),
                new MiniChart.Row("Dulzor", 1, 5)));

        Plan plan = PAINTER.plan(chart, 800f, 240f);

        assertThat(plan.labels()).extracting(label -> label.text().fontSize()).containsOnly(plan.labels().get(0).text().fontSize());
        assertThat(plan.labels()).allMatch(label -> label.text().width() <= label.width() + 0.01);
        assertThat(plan.height()).isLessThanOrEqualTo(240f);
    }

    @Test
    void paintingDrawsTheFilledMarksInTheirColour() {
        MiniChart chart = new MiniChart(MiniChart.Kind.BARS, null, null, List.of(new MiniChart.Row("Arcilla", 5)));
        Plan plan = PAINTER.plan(chart, WIDTH, 72f);
        BufferedImage canvas = new BufferedImage(1000, 200, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = canvas.createGraphics();
        graphics.setColor(SlidePalette.CREAM);
        graphics.fillRect(0, 0, 1000, 200);
        plan.paint(graphics, 70, 40);
        graphics.dispose();

        Rectangle2D fill = plan.marks().stream().filter(Mark::filled).findFirst().orElseThrow().shape().getBounds2D();
        Color sampled = new Color(canvas.getRGB((int) (70 + fill.getCenterX()), (int) (40 + fill.getCenterY())));
        assertThat(sampled).isEqualTo(MiniChartPainter.FIRST_SIDE);
        assertThat(new Color(canvas.getRGB(5, 5))).isEqualTo(SlidePalette.CREAM);
    }

    private static List<Mark> row(Plan plan, int row) {
        return plan.marks().stream().filter(mark -> mark.row() == row).toList();
    }

    private static double centreY(Mark mark) {
        return mark.shape().getBounds2D().getCenterY();
    }

    private static boolean inside(Mark mark, Plan plan) {
        Rectangle2D bounds = mark.shape().getBounds2D();
        return bounds.getMinX() >= -0.01 && bounds.getMaxX() <= plan.width() + 0.01 && bounds.getMinY() >= -0.01
                && bounds.getMaxY() <= plan.height() + 0.01;
    }
}
