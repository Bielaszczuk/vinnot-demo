package com.vinnot.marketing.application.model;

import com.vinnot.marketing.domain.model.MiniChart;
import com.vinnot.marketing.domain.model.PostLanguage;
import com.vinnot.marketing.domain.model.SlideLayout;
import com.vinnot.marketing.domain.model.SpotKey;

import java.util.List;

/**
 * The copy of one language an administrator typed (#497: the other language stays as it is); validated by the domain with
 * the same limits as generated copy. Each slide may carry its design (#556); a slide without a layout is the plain card.
 */
public record EditSocialPostCommand(PostLanguage language, String hook, List<Slide> slides, String caption, List<String> hashtags,
        String altText, String cta) {

    public record Slide(String title, String body, SlideLayout layout, SpotKey spot, SpotKey versusSpot, MiniChart chart) {

        /** A slide without design. */
        public Slide(String title, String body) {
            this(title, body, null, null, null, null);
        }
    }
}
