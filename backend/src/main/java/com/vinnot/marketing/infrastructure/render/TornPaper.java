package com.vinnot.marketing.infrastructure.render;

import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.util.Random;

/**
 * The torn-paper caption strip of a designed slide (#556): a band whose top and bottom edges are ripped, drawn over a soft
 * shadow. The rips come from a seeded {@link Random}, so the same slide always looks the same.
 */
final class TornPaper {
    /** How far a rip may reach into the band from its nominal edge, in pixels. */
    static final float TEAR = 10f;
    private static final float STEP = 16f;
    private static final float SIDE_STEP = 22f;
    private static final float SIDE_TEAR = 4f;
    private static final float SHADOW_OFFSET = 6f;
    private static final long SEED = 0x5EED_556L;

    private TornPaper() {
    }

    /** The strip outline inside {@code x, y, width, height}; {@code variant} picks another pattern of rips. */
    static Shape strip(float x, float y, float width, float height, int variant) {
        Random random = new Random(SEED + variant);
        Path2D.Float path = new Path2D.Float();
        final float right = x + width;
        final float bottom = y + height;
        path.moveTo(x, y + TEAR + rip(random, TEAR));
        for (float cursor = x + STEP; cursor < right; cursor += STEP) {
            path.lineTo(cursor, y + TEAR + rip(random, TEAR));
        }
        path.lineTo(right, y + TEAR + rip(random, TEAR));
        for (float cursor = y + TEAR + SIDE_STEP; cursor < bottom - TEAR; cursor += SIDE_STEP) {
            path.lineTo(right - SIDE_TEAR + rip(random, SIDE_TEAR), cursor);
        }
        path.lineTo(right, bottom - TEAR + rip(random, TEAR));
        for (float cursor = right - STEP; cursor > x; cursor -= STEP) {
            path.lineTo(cursor, bottom - TEAR + rip(random, TEAR));
        }
        path.lineTo(x, bottom - TEAR + rip(random, TEAR));
        for (float cursor = bottom - TEAR - SIDE_STEP; cursor > y + TEAR; cursor -= SIDE_STEP) {
            path.lineTo(x + SIDE_TEAR + rip(random, SIDE_TEAR), cursor);
        }
        path.closePath();
        return path;
    }

    /** Draws the shadow, then the strip. */
    static void paint(Graphics2D graphics, Shape strip) {
        graphics.setColor(SlidePalette.STRIP_SHADOW);
        graphics.fill(AffineTransform.getTranslateInstance(0, SHADOW_OFFSET).createTransformedShape(strip));
        graphics.setColor(SlidePalette.STRIP);
        graphics.fill(strip);
    }

    /** A rip in {@code [-reach, reach]}. */
    private static float rip(Random random, float reach) {
        return (random.nextFloat() * 2f - 1f) * reach;
    }
}
