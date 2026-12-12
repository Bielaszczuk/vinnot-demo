package com.vinnot.marketing.infrastructure.render;

import com.vinnot.marketing.domain.model.MiniChart;
import com.vinnot.marketing.domain.model.PostCopy;
import com.vinnot.marketing.domain.model.SlideLayout;
import com.vinnot.marketing.domain.model.SpotKey;
import com.vinnot.marketing.infrastructure.render.SlidePainter.Region;
import com.vinnot.marketing.infrastructure.render.SlidePainter.TextStyle;
import com.vinnot.marketing.infrastructure.render.SlideStack.Block;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import static com.vinnot.marketing.infrastructure.render.SlideStack.gap;
import static com.vinnot.marketing.infrastructure.render.SlideStack.stack;

/**
 * Lays out a content slide that has a design (#556), after the divin_fr carousels: one watercolor spot, the headline in big
 * words under it and the caption on a torn-paper strip. {@code CHART} adds the mini chart between the headline and the
 * strip (the spot shrinks or steps aside when there is no room), {@code VERSUS} shows the two spots side by side with a
 * "vs" and, when the slide has one, the mirrored chart. A slide without a spot, or whose spot has no art, shows the pillar
 * vignette instead; without either the words take the whole card. The plain card of slides without a design stays in
 * {@link SlidePainter}.
 */
final class DesignedSlidePainter {
    private static final TextStyle HEADLINE = new TextStyle(120, 48, 0.92f);
    private static final TextStyle CAPTION = new TextStyle(46, 26, 1.05f);
    private static final float VS_SIZE = 84f;
    private static final String VS = "vs";

    private static final float GAP = 32f;
    private static final float STRIP_BLEED = 40f;
    private static final float STRIP_PAD_X = 28f;
    private static final float STRIP_PAD_Y = 30f;
    private static final float SPOT_WIDTH_SHARE = 0.82f;
    private static final float SPOT_MIN = 120f;
    private static final float VS_GAP = 120f;
    private static final float KEY_WIDTH = 72f;
    private static final float KEY_HEIGHT = 8f;
    private static final float KEY_GAP = 18f;

    private final SlideGeometry geometry;
    private final SlideFonts fonts;
    private final SlidePainter frame;
    private final SpotArt art;
    private final MiniChartPainter charts;

    /** The spot art of a slide, decoded at full size; the painter scales and releases it. */
    interface SpotArt {
        Optional<BufferedImage> spot(SpotKey spot);

        /** The pillar vignette, for a slide without a spot or whose spot has no art. */
        Optional<BufferedImage> fallback();
    }

    DesignedSlidePainter(SlideGeometry geometry, SlideFonts fonts, SlidePainter frame, SpotArt art) {
        this.geometry = geometry;
        this.fonts = fonts;
        this.frame = frame;
        this.art = art;
        this.charts = new MiniChartPainter(fonts);
    }

    /** Paints the slide and returns where each part went. */
    Plan paint(Graphics2D graphics, PostCopy.Slide slide, int position, int total) {
        if (!slide.designed()) {
            throw new IllegalArgumentException("slide has no design");
        }
        Region free = frame.contentChrome(graphics, position, total, false);
        Shares shares = Shares.of(slide);
        float region = free.height();
        FittedText headline = fit(slide.title(), fonts.display(), HEADLINE, geometry.safeWidth(), region * shares.headline());
        float captionWidth = geometry.safeWidth() - 2f * STRIP_PAD_X;
        FittedText caption = fit(slide.body(), fonts.body(), CAPTION, captionWidth, region * shares.caption());
        float stripHeight = caption.height() + 2f * (STRIP_PAD_Y + TornPaper.TEAR);
        MiniChartPainter.Plan chart = Objects.isNull(slide.chart()) ? null
                : charts.plan(slide.chart(), geometry.safeWidth(), region * shares.chart());

        float fixed = headline.height() + GAP + stripHeight + (Objects.isNull(chart) ? 0f : chart.height() + GAP);
        float room = Math.min(region * shares.art(), region - fixed - GAP);
        List<BufferedImage> images = room < SPOT_MIN ? List.of() : images(slide, room, Objects.nonNull(chart));
        try {
            List<Part> parts = new ArrayList<>();
            List<Block> blocks = new ArrayList<>();
            if (!images.isEmpty()) {
                blocks.add(art(images, Objects.nonNull(chart) && images.size() == 2, blocks.size(), parts));
                blocks.add(gap(GAP));
            }
            blocks.add(headline(headline, blocks.size(), parts));
            blocks.add(gap(GAP));
            if (Objects.nonNull(chart)) {
                blocks.add(chart(chart, blocks.size(), parts));
                blocks.add(gap(GAP));
            }
            blocks.add(strip(caption, stripHeight, captionWidth, position, blocks.size(), parts));
            float[] tops = stack(graphics, blocks, free.top(), free.bottom());
            List<Placed> placed = parts.stream().map(part -> new Placed(part.kind(), new Rectangle2D.Float(part.x(),
                    tops[part.block()] + part.y(), part.width(), part.height()))).toList();
            return new Plan(placed, free, chart);
        } finally {
            images.forEach(BufferedImage::flush);
        }
    }

    /** The scaled art: one spot, or the two sides of a versus slide when both have art. */
    private List<BufferedImage> images(PostCopy.Slide slide, float room, boolean withChart) {
        Optional<BufferedImage> second = slide.layout() == SlideLayout.VERSUS ? art.spot(slide.versusSpot()) : Optional.empty();
        List<BufferedImage> found = Stream.of(primary(slide), second).flatMap(Optional::stream).toList();
        if (found.size() == 1) {
            return List.of(scaled(found.get(0), geometry.safeWidth() * SPOT_WIDTH_SHARE, room));
        }
        float side = (geometry.safeWidth() - VS_GAP) / 2f;
        float height = room - (withChart ? KEY_GAP + KEY_HEIGHT : 0f);
        return found.stream().map(image -> scaled(image, side, height)).toList();
    }

    private Optional<BufferedImage> primary(PostCopy.Slide slide) {
        return art.spot(slide.spot()).or(art::fallback);
    }

    /** {@code image} fitted into the slot with premultiplied alpha; the full-size source is released. */
    private static BufferedImage scaled(BufferedImage image, float width, float height) {
        try {
            return ImageScaling.fitPremultiplied(image, Math.round(width), Math.round(height));
        } finally {
            image.flush();
        }
    }

    private Block art(List<BufferedImage> images, boolean keyed, int block, List<Part> parts) {
        float keyRoom = keyed ? KEY_GAP + KEY_HEIGHT : 0f;
        float imagesHeight = (float) images.stream().mapToInt(BufferedImage::getHeight).max().orElse(0);
        float height = imagesHeight + keyRoom;
        if (images.size() == 1) {
            BufferedImage image = images.get(0);
            int x = (geometry.width() - image.getWidth()) / 2;
            parts.add(new Part(Kind.SPOT, block, x, 0f, image.getWidth(), image.getHeight()));
            return new Block(height, (graphics, top) -> graphics.drawImage(image, x, Math.round(top), null));
        }
        float centre = geometry.width() / 2f;
        float sideCentre = (geometry.safeWidth() - VS_GAP) / 4f + VS_GAP / 2f;
        BufferedImage first = images.get(0);
        BufferedImage second = images.get(1);
        int firstX = Math.round(centre - sideCentre - first.getWidth() / 2f);
        int secondX = Math.round(centre + sideCentre - second.getWidth() / 2f);
        FittedText vs = TextFitter.line(VS, fonts.displayItalic(), VS_SIZE, 0f);
        float vsLeft = centre - vs.width() / 2f;
        float vsOffset = (imagesHeight - vs.height()) / 2f;
        parts.add(new Part(Kind.SPOT, block, firstX, imagesHeight - first.getHeight(), first.getWidth(), first.getHeight()));
        parts.add(new Part(Kind.VERSUS_SPOT, block, secondX, imagesHeight - second.getHeight(), second.getWidth(), second.getHeight()));
        parts.add(new Part(Kind.VS, block, vsLeft, vsOffset, vs.width(), vs.height()));
        return new Block(height, (graphics, top) -> {
            graphics.drawImage(first, firstX, Math.round(top + imagesHeight - first.getHeight()), null);
            graphics.drawImage(second, secondX, Math.round(top + imagesHeight - second.getHeight()), null);
            vs.drawAligned(graphics, SlidePalette.WINE, vsLeft, top + vsOffset, vs.width(), 0f);
            if (keyed) {
                float keyTop = top + imagesHeight + KEY_GAP;
                key(graphics, firstX + first.getWidth() / 2f, keyTop, MiniChartPainter.FIRST_SIDE);
                key(graphics, secondX + second.getWidth() / 2f, keyTop, MiniChartPainter.SECOND_SIDE);
            }
        });
    }

    /** The short colour bar under a versus spot that ties it to its side of the chart. */
    private static void key(Graphics2D graphics, float centre, float top, Color color) {
        Shape bar = new RoundRectangle2D.Float(centre - KEY_WIDTH / 2f, top, KEY_WIDTH, KEY_HEIGHT, KEY_HEIGHT, KEY_HEIGHT);
        graphics.setColor(color);
        graphics.fill(bar);
    }

    private Block headline(FittedText headline, int block, List<Part> parts) {
        parts.add(new Part(Kind.HEADLINE, block, geometry.left() + (geometry.safeWidth() - headline.width()) / 2f, 0f, headline.width(),
                headline.height()));
        return new Block(headline.height(), (graphics, top) -> headline.drawCentered(graphics, SlidePalette.WINE, geometry.left(), top,
                geometry.safeWidth()));
    }

    private Block chart(MiniChartPainter.Plan chart, int block, List<Part> parts) {
        float left = geometry.left() + (geometry.safeWidth() - chart.width()) / 2f;
        parts.add(new Part(Kind.CHART, block, left, 0f, chart.width(), chart.height()));
        return new Block(chart.height(), (graphics, top) -> chart.paint(graphics, left, top));
    }

    private Block strip(FittedText caption, float height, float captionWidth, int position, int block, List<Part> parts) {
        float left = geometry.left() - STRIP_BLEED;
        float width = geometry.safeWidth() + 2f * STRIP_BLEED;
        float captionLeft = geometry.left() + STRIP_PAD_X;
        float captionOffset = TornPaper.TEAR + STRIP_PAD_Y;
        parts.add(new Part(Kind.STRIP, block, left, 0f, width, height));
        parts.add(new Part(Kind.CAPTION, block, captionLeft + (captionWidth - caption.width()) / 2f, captionOffset, caption.width(),
                caption.height()));
        return new Block(height, (graphics, top) -> {
            TornPaper.paint(graphics, TornPaper.strip(left, top, width, height, position));
            caption.drawCentered(graphics, SlidePalette.SEPIA, captionLeft, top + captionOffset, captionWidth);
        });
    }

    private static FittedText fit(String text, Font font, TextStyle style, float width, float maxHeight) {
        return TextFitter.fit(text, font, style.maxSize(), style.minSize(), width, maxHeight, style.lineSpacing());
    }

    /** How much of the free region each part may take on a layout. */
    private record Shares(float art, float headline, float chart, float caption) {
        private static final Shares SPOT = new Shares(0.48f, 0.20f, 0f, 0.22f);
        private static final Shares CHART = new Shares(0.26f, 0.16f, 0.28f, 0.18f);
        private static final Shares VERSUS = new Shares(0.40f, 0.18f, 0f, 0.20f);
        private static final Shares VERSUS_CHART = new Shares(0.26f, 0.16f, 0.24f, 0.18f);

        static Shares of(PostCopy.Slide slide) {
            MiniChart chart = slide.chart();
            return switch (slide.layout()) {
                case SPOT -> SPOT;
                case CHART -> CHART;
                case VERSUS -> Objects.isNull(chart) ? VERSUS : VERSUS_CHART;
            };
        }
    }

    /** A part of the slide relative to the top of its block (an index into the stacked blocks). */
    private record Part(Kind kind, int block, float x, float y, float width, float height) {
    }

    /** What a placed rectangle holds. */
    enum Kind {
        SPOT,
        VERSUS_SPOT,
        VS,
        HEADLINE,
        CHART,
        STRIP,
        CAPTION
    }

    /** One part of the slide where it was drawn, in canvas pixels. */
    record Placed(Kind kind, Rectangle2D bounds) {
    }

    /** Where the parts of a designed slide went, the free region they had and the chart layout when there is one. */
    record Plan(List<Placed> parts, Region free, MiniChartPainter.Plan chart) {

        Plan {
            parts = List.copyOf(parts);
        }

        List<Placed> of(Kind kind) {
            return parts.stream().filter(part -> part.kind() == kind).toList();
        }
    }
}
