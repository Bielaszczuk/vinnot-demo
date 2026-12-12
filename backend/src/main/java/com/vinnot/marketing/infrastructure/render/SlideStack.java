package com.vinnot.marketing.infrastructure.render;

import com.vinnot.marketing.application.port.out.SlideRenderer;

import java.awt.Graphics2D;
import java.util.List;

/**
 * Vertical stacking of slide blocks (#492): the blocks are drawn one under the other and centred as a group in a region.
 * Every box is budgeted from the same region, so an overflow is a layout defect and fails instead of drawing text over art.
 */
final class SlideStack {

    private SlideStack() {
    }

    /**
     * Draws the blocks one under the other, centred as a group between {@code top} and {@code bottom}, and returns the top
     * of every block in order.
     */
    static float[] stack(Graphics2D graphics, List<Block> blocks, float top, float bottom) {
        float total = height(blocks);
        if (total > bottom - top + 1f) {
            throw new SlideRenderer.SlideRenderingException(SlideRenderer.Reason.TEXT_DOES_NOT_FIT,
                    "Slide layout of " + Math.round(total) + "px overflows its " + Math.round(bottom - top) + "px region");
        }
        float cursor = top + Math.max(0f, (bottom - top - total) / 2f);
        float[] tops = new float[blocks.size()];
        for (int index = 0; index < blocks.size(); index++) {
            Block block = blocks.get(index);
            tops[index] = cursor;
            block.painter().paint(graphics, cursor);
            cursor += block.height();
        }
        return tops;
    }

    static float height(List<Block> blocks) {
        return (float) blocks.stream().mapToDouble(Block::height).sum();
    }

    static Block gap(float height) {
        return new Block(height, (graphics, top) -> { });
    }

    /** One stacked element: its height and how it draws itself from a given top. */
    record Block(float height, Painter painter) {
    }

    @FunctionalInterface
    interface Painter {
        void paint(Graphics2D graphics, float top);
    }
}
