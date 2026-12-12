package com.vinnot.marketing.domain.model;

import com.vinnot.marketing.domain.exception.InvalidPostCopyException;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * A small chart drawn on a content slide (#556): {@code DOTS} rows of one to five dots (body, tannin, acidity), {@code BARS}
 * the same as bars (how much water or heat a soil keeps) and {@code SCALE} markers on one line from {@code from} to
 * {@code to} (light to full body). Each row has a label up to 24 characters and a value from 1 to 5; on a {@code VERSUS}
 * slide each row also carries the value of the second side in {@code versus}. Charts hold 1 to 5 rows, and {@code from} and
 * {@code to} (up to 24 characters) are required on a scale and optional otherwise.
 */
public record MiniChart(Kind kind, String from, String to, List<Row> rows) {
    public static final int ROWS_MIN = 1;
    public static final int ROWS_MAX = 5;
    public static final int LABEL_MAX = 24;
    public static final int VALUE_MIN = 1;
    public static final int VALUE_MAX = 5;

    /** How the rows are drawn. */
    public enum Kind {
        DOTS,
        BARS,
        SCALE;

        /** The kind of a name, ignoring case and surrounding spaces; empty for a blank or unknown name. */
        public static Optional<Kind> find(String name) {
            if (Objects.isNull(name) || name.isBlank()) {
                return Optional.empty();
            }
            String wanted = name.strip().toUpperCase(Locale.ROOT);
            return Arrays.stream(values()).filter(kind -> kind.name().equals(wanted)).findFirst();
        }

        /** The kind of a name; a blank or unknown name breaks the copy. */
        public static Kind fromName(String name) {
            return find(name).orElseThrow(() -> new InvalidPostCopyException("chart kind must be DOTS, BARS or SCALE"));
        }
    }

    /** One row: a label, its value and, on a versus slide, the second side's value. */
    public record Row(String label, int value, Integer versus) {
        public Row {
            label = text(label, "chart label", true);
            value = value(value);
            versus = Objects.isNull(versus) ? null : value(versus);
        }

        /** A row without a second side. */
        public Row(String label, int value) {
            this(label, value, null);
        }

        private static int value(int value) {
            if (value < VALUE_MIN || value > VALUE_MAX) {
                throw new InvalidPostCopyException("chart values must be " + VALUE_MIN + " to " + VALUE_MAX);
            }
            return value;
        }
    }

    public MiniChart {
        if (Objects.isNull(kind)) {
            throw new InvalidPostCopyException("chart kind is required");
        }
        from = text(from, "chart from", kind == Kind.SCALE);
        to = text(to, "chart to", kind == Kind.SCALE);
        if (Objects.isNull(rows) || rows.size() < ROWS_MIN || rows.size() > ROWS_MAX) {
            throw new InvalidPostCopyException("chart rows must hold " + ROWS_MIN + " to " + ROWS_MAX + " items");
        }
        if (rows.stream().anyMatch(Objects::isNull)) {
            throw new InvalidPostCopyException("chart rows cannot hold a missing row");
        }
        rows = List.copyOf(rows);
    }

    /** Whether every row carries a second side; a chart has either all rows with one or none. */
    public boolean compares() {
        return rows.stream().allMatch(row -> Objects.nonNull(row.versus()));
    }

    /** Whether no row carries a second side. */
    public boolean single() {
        return rows.stream().allMatch(row -> Objects.isNull(row.versus()));
    }

    private static String text(String value, String field, boolean required) {
        if (Objects.isNull(value) || value.isBlank()) {
            if (required) {
                throw new InvalidPostCopyException(field + " is required");
            }
            return null;
        }
        String trimmed = value.strip();
        if (trimmed.length() > LABEL_MAX) {
            throw new InvalidPostCopyException(field + " must hold at most " + LABEL_MAX + " characters");
        }
        return trimmed;
    }
}
