package com.vinnot.marketing.infrastructure.render;

import com.vinnot.marketing.domain.model.MiniChart;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Lays out the {@link MiniChart} of a content slide (#556) in a box of a given width. {@code DOTS} draws one row of five
 * dots per label with the value filled, {@code BARS} one track per label filled to the value, and {@code SCALE} one line
 * from {@code from} to {@code to} with a marker per value. A chart that compares two sides (on a {@code VERSUS} slide)
 * is mirrored: the label in the middle, the first side growing to the left in wine and the second to the right in olive,
 * under the spot of each side. The plan is computed first so its marks can be checked without reading pixels.
 */
final class MiniChartPainter {
    static final Color FIRST_SIDE = SlidePalette.WINE;
    static final Color SECOND_SIDE = SlidePalette.OLIVE;
    /** Empty dots and tracks: the wine at low opacity over the paper. */
    static final Color EMPTY = new Color(SlidePalette.WINE.getRed(), SlidePalette.WINE.getGreen(), SlidePalette.WINE.getBlue(), 56);

    private static final float ROW_PITCH_MAX = 72f;
    private static final float LABEL_SHARE = 0.40f;
    private static final float MIRRORED_LABEL_SHARE = 0.34f;
    private static final float COLUMN_GAP = 24f;
    private static final float DOT_SHARE_OF_PITCH = 0.56f;
    private static final float DOT_SHARE_OF_SLOT = 0.62f;
    private static final float BAR_SHARE_OF_PITCH = 0.40f;
    private static final float BAR_HEIGHT_MAX = 28f;
    private static final float RING_WIDTH = 3f;
    private static final float LABEL_MAX_SIZE = 30f;
    private static final float LABEL_MIN_SIZE = 18f;
    private static final float LABEL_SHARE_OF_PITCH = 0.92f;
    private static final float SCALE_ROW_MAX = 56f;
    private static final int SCALE_ROWS = 4;
    private static final float SCALE_END_PADDING = 28f;
    private static final float SCALE_LINE_HEIGHT = 6f;
    private static final float MARKER_SHARE_OF_ROW = 0.56f;
    private static final float SCALE_LABEL_SPAN = 1.8f;
    private static final float SCALE_END_SHARE = 0.45f;
    private static final String GROUP_SEPARATOR = " · ";
    private static final int STEPS = MiniChart.VALUE_MAX - MiniChart.VALUE_MIN;
    private static final float CENTRE = 0.5f;

    private final SlideFonts fonts;

    MiniChartPainter(SlideFonts fonts) {
        this.fonts = fonts;
    }

    /** The chart laid out in {@code width} and at most {@code maxHeight}, at the origin. */
    Plan plan(MiniChart chart, float width, float maxHeight) {
        return switch (chart.kind()) {
            case DOTS -> rows(chart, width, maxHeight, true);
            case BARS -> rows(chart, width, maxHeight, false);
            case SCALE -> scale(chart, width, maxHeight);
        };
    }

    private Plan rows(MiniChart chart, float width, float maxHeight, boolean dots) {
        boolean mirrored = chart.compares();
        float pitch = Math.min(ROW_PITCH_MAX, maxHeight / chart.rows().size());
        float labelWidth = width * (mirrored ? MIRRORED_LABEL_SHARE : LABEL_SHARE);
        List<Mark> marks = new ArrayList<>();
        List<Label> labels = new ArrayList<>();
        List<FittedText> fitted = uniform(chart.rows().stream().map(MiniChart.Row::label).toList(), labelWidth, pitch);
        for (int index = 0; index < chart.rows().size(); index++) {
            MiniChart.Row row = chart.rows().get(index);
            float top = index * pitch;
            float centre = top + pitch / 2f;
            FittedText label = fitted.get(index);
            if (mirrored) {
                float side = (width - labelWidth) / 2f - COLUMN_GAP;
                labels.add(new Label(row.label(), label, side + COLUMN_GAP, centre - label.height() / 2f, labelWidth, CENTRE, SlidePalette.SEPIA));
                marks.addAll(series(index, row.value(), side, side, centre, pitch, dots, Side.FIRST));
                marks.addAll(series(index, row.versus(), width - side, side, centre, pitch, dots, Side.SECOND));
            } else {
                labels.add(new Label(row.label(), label, 0f, centre - label.height() / 2f, labelWidth, CENTRE, SlidePalette.SEPIA));
                float start = labelWidth + COLUMN_GAP;
                marks.addAll(series(index, row.value(), start, width - start, centre, pitch, dots, Side.SINGLE));
            }
        }
        return new Plan(width, pitch * chart.rows().size(), marks, labels);
    }

    /**
     * One row's marks in a band of {@code length} that starts at {@code edge}: to the right for a single or second side, to
     * the left (towards the middle label) for the first side.
     */
    private static List<Mark> series(int row, int value, float edge, float length, float centre, float pitch, boolean dots, Side side) {
        float direction = side == Side.FIRST ? -1f : 1f;
        Color color = side == Side.SECOND ? SECOND_SIDE : FIRST_SIDE;
        List<Mark> marks = new ArrayList<>();
        if (dots) {
            float slot = length / MiniChart.VALUE_MAX;
            float diameter = Math.min(pitch * DOT_SHARE_OF_PITCH, slot * DOT_SHARE_OF_SLOT);
            for (int dot = 0; dot < MiniChart.VALUE_MAX; dot++) {
                float x = edge + direction * slot * (dot + CENTRE);
                Shape shape = new Ellipse2D.Float(x - diameter / 2f, centre - diameter / 2f, diameter, diameter);
                marks.add(new Mark(shape, dot < value ? color : EMPTY, dot < value, row, side));
            }
            return marks;
        }
        float height = Math.min(BAR_HEIGHT_MAX, pitch * BAR_SHARE_OF_PITCH);
        float filled = length * value / MiniChart.VALUE_MAX;
        float trackLeft = direction < 0 ? edge - length : edge;
        float fillLeft = direction < 0 ? edge - filled : edge;
        marks.add(new Mark(new RoundRectangle2D.Float(trackLeft, centre - height / 2f, length, height, height, height), EMPTY, false, row,
                side));
        marks.add(new Mark(new RoundRectangle2D.Float(fillLeft, centre - height / 2f, filled, height, height, height), color, true, row,
                side));
        return marks;
    }

    private Plan scale(MiniChart chart, float width, float maxHeight) {
        float row = Math.min(SCALE_ROW_MAX, maxHeight / SCALE_ROWS);
        float start = SCALE_END_PADDING;
        float length = width - 2f * SCALE_END_PADDING;
        float lineCentre = row + row / 2f;
        float labelWidth = Math.min(width, length / STEPS * SCALE_LABEL_SPAN);
        List<Mark> marks = new ArrayList<>();
        List<Label> labels = new ArrayList<>();
        marks.add(new Mark(new RoundRectangle2D.Float(start, lineCentre - SCALE_LINE_HEIGHT / 2f, length, SCALE_LINE_HEIGHT,
                SCALE_LINE_HEIGHT, SCALE_LINE_HEIGHT), EMPTY, false, -1, Side.SINGLE));
        Map<Integer, List<String>> byValue = new TreeMap<>();
        Map<Integer, Integer> firstRow = new LinkedHashMap<>();
        for (int index = 0; index < chart.rows().size(); index++) {
            MiniChart.Row entry = chart.rows().get(index);
            byValue.computeIfAbsent(entry.value(), value -> new ArrayList<>()).add(entry.label());
            firstRow.putIfAbsent(entry.value(), index);
        }
        float diameter = row * MARKER_SHARE_OF_ROW;
        int order = 0;
        for (Map.Entry<Integer, List<String>> group : byValue.entrySet()) {
            float x = start + length * (group.getKey() - MiniChart.VALUE_MIN) / STEPS;
            marks.add(new Mark(new Ellipse2D.Float(x - diameter / 2f, lineCentre - diameter / 2f, diameter, diameter), FIRST_SIDE, true,
                    firstRow.get(group.getKey()), Side.SINGLE));
            String joined = String.join(GROUP_SEPARATOR, group.getValue());
            FittedText text = label(joined, labelWidth, row);
            float left = Math.max(0f, Math.min(width - labelWidth, x - labelWidth / 2f));
            float bandTop = order % 2 == 0 ? 0f : row * 2f;
            labels.add(new Label(joined, text, left, bandTop + (row - text.height()) / 2f, labelWidth, CENTRE, SlidePalette.SEPIA));
            order++;
        }
        float endWidth = width * SCALE_END_SHARE;
        FittedText from = label(chart.from(), endWidth, row);
        FittedText to = label(chart.to(), endWidth, row);
        float endTop = row * (SCALE_ROWS - 1);
        labels.add(new Label(chart.from(), from, 0f, endTop + (row - from.height()) / 2f, endWidth, 0f, SlidePalette.OLIVE));
        labels.add(new Label(chart.to(), to, width - endWidth, endTop + (row - to.height()) / 2f, endWidth, 1f, SlidePalette.OLIVE));
        return new Plan(width, row * SCALE_ROWS, marks, labels);
    }

    private FittedText label(String text, float width, float pitch) {
        return label(text, width, pitch, LABEL_MAX_SIZE);
    }

    private FittedText label(String text, float width, float pitch, float maxSize) {
        Font font = fonts.bodyMedium();
        return TextFitter.fit(text, font, maxSize, Math.min(maxSize, LABEL_MIN_SIZE), width, pitch * LABEL_SHARE_OF_PITCH, 1.0f);
    }

    /** The row labels at one size, the largest at which every label fits, so the rows read as one list. */
    private List<FittedText> uniform(List<String> texts, float width, float pitch) {
        List<FittedText> fitted = texts.stream().map(text -> label(text, width, pitch)).toList();
        float size = (float) fitted.stream().mapToDouble(FittedText::fontSize).min().orElse(LABEL_MAX_SIZE);
        return fitted.stream().allMatch(text -> text.fontSize() == size) ? fitted
                : texts.stream().map(text -> label(text, width, pitch, size)).toList();
    }

    /** Which series a mark belongs to: the only one, or the first or second side of a comparison. */
    enum Side {
        SINGLE,
        FIRST,
        SECOND
    }

    /** One dot, track or bar; {@code filled} marks count towards a value. {@code row} is -1 for the scale line. */
    record Mark(Shape shape, Color color, boolean filled, int row, Side side) {
    }

    /** A label ({@code source} is its text) fitted to its column, placed by {@code alignment} (0 left, 0.5 centre, 1 right). */
    record Label(String source, FittedText text, float left, float top, float width, float alignment, Color color) {
    }

    /** A laid-out chart at the origin: its size, marks and labels. */
    record Plan(float width, float height, List<Mark> marks, List<Label> labels) {

        Plan {
            marks = List.copyOf(marks);
            labels = List.copyOf(labels);
        }

        /** The filled marks of one row and side. */
        long filled(int row, Side side) {
            return marks.stream().filter(mark -> mark.filled() && mark.row() == row && mark.side() == side).count();
        }

        void paint(Graphics2D graphics, float x, float y) {
            AffineTransform saved = graphics.getTransform();
            Stroke stroke = graphics.getStroke();
            try {
                graphics.translate(x, y);
                for (Mark mark : marks) {
                    graphics.setColor(mark.color());
                    if (mark.filled() || !(mark.shape() instanceof Ellipse2D)) {
                        graphics.fill(mark.shape());
                    } else {
                        graphics.setStroke(new BasicStroke(RING_WIDTH));
                        graphics.draw(mark.shape());
                        graphics.setStroke(stroke);
                    }
                }
                for (Label label : labels) {
                    label.text().drawAligned(graphics, label.color(), label.left(), label.top(), label.width(), label.alignment());
                }
            } finally {
                graphics.setTransform(saved);
                graphics.setStroke(stroke);
            }
        }
    }
}
