package com.vinnot.marketing.infrastructure.web.dto;

import com.vinnot.marketing.application.model.EditSocialPostCommand;
import com.vinnot.marketing.domain.model.MiniChart;
import com.vinnot.marketing.domain.model.PostLanguage;
import com.vinnot.marketing.domain.model.SlideLayout;
import com.vinnot.marketing.domain.model.SpotKey;

import java.util.List;
import java.util.Objects;

/**
 * Body of {@code PUT /admin/social-posts/{id}}: the edited copy of one language ({@code "es"} or {@code "en"}, #497); a
 * missing or other language is a 400, and the domain validates the copy's limits. Each slide may carry its design (#556):
 * {@code layout} ({@code SPOT}, {@code CHART} or {@code VERSUS}), the {@code spot} and {@code versusSpot} catalog codes and
 * a {@code chart}; an unknown layout, spot or chart kind, or a missing chart row, is a 400 {@code INVALID_POST_COPY}, and so
 * is a {@code VERSUS} slide without both spots (reason {@code SLIDE_VERSUS_SPOTS} in {@code details}).
 */
public record EditSocialPostRequest(String language, String hook, List<Slide> slides, String caption, List<String> hashtags,
        String altText, String cta) {

    public record Slide(String title, String body, String layout, String spot, String versusSpot, Chart chart) {

        EditSocialPostCommand.Slide toCommand() {
            return new EditSocialPostCommand.Slide(title, body, SlideLayout.fromName(layout), SpotKey.fromCode(spot),
                    SpotKey.fromCode(versusSpot), Objects.isNull(chart) ? null : chart.toChart());
        }
    }

    public record Chart(String kind, String from, String to, List<ChartRow> rows) {

        MiniChart toChart() {
            // A missing row stays missing, so the chart rejects it as invalid copy instead of failing here.
            return new MiniChart(MiniChart.Kind.fromName(kind), from, to, Objects.isNull(rows) ? null : rows.stream()
                    .map(row -> Objects.isNull(row) ? null
                            : new MiniChart.Row(row.label(), Objects.requireNonNullElse(row.value(), 0), row.versus()))
                    .toList());
        }
    }

    public record ChartRow(String label, Integer value, Integer versus) { }

    public EditSocialPostCommand toCommand() {
        return new EditSocialPostCommand(PostLanguage.fromCode(language), hook, Objects.isNull(slides) ? null
                : slides.stream().map(slide -> Objects.isNull(slide) ? new EditSocialPostCommand.Slide(null, null) : slide.toCommand())
                        .toList(), caption, hashtags, altText, cta);
    }
}
