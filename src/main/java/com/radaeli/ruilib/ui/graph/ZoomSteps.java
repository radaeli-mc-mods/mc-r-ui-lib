package com.radaeli.ruilib.ui.graph;

import java.util.Arrays;

/**
 * The zooms at which a unit covers whole physical pixels, so that text stays sharp. Around 25, 50, 100, 150
 * and 200%; with two pixels per unit they are exactly those, and only the farthest covers half a pixel.
 */
final class ZoomSteps {
    private static final double[] WANTED = {0.25, 0.5, 1, 1.5, 2};

    private ZoomSteps() {
    }

    static double[] of(int pixelsPerUnit) {
        int scale = Math.max(1, pixelsPerUnit);
        return Arrays.stream(WANTED).map(zoom -> {
            double pixels = zoom * scale;
            return pixels < 1 && zoom == WANTED[0] ? 0.5 / scale : Math.max(1, Math.round(pixels)) / (double) scale;
        }).distinct().toArray();
    }

    static int nearest(double[] steps, double zoom) {
        int best = 0;
        for (int i = 1; i < steps.length; i++) {
            if (Math.abs(Math.log(steps[i] / zoom)) < Math.abs(Math.log(steps[best] / zoom))) best = i;
        }
        return best;
    }
}
