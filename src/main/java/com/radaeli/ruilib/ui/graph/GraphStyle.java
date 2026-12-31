package com.radaeli.ruilib.ui.graph;

import com.radaeli.ruilib.ui.UiPaint;
import com.radaeli.ruilib.ui.UiPalette;
import com.radaeli.ruilib.ui.UiTheme;

/** Colors of a canvas. Pins, icons and frames bring their own. */
public record GraphStyle(int background, int dot, int card, int header, int border, int shadow, int field, int fieldBorder,
                         int text, int label, int quiet, int link, int selected, int warning, int error, int fired,
                         int stripeLight, int stripeDark) {
    public static GraphStyle of(UiTheme theme) {
        UiPalette palette = theme.palette();
        int card = palette.panel() | 0xFF000000;
        int background = UiPaint.mixColor(card, 0xFF000000, 0.28);
        boolean light = (card >> 8 & 0xFF) > 0x80;
        int quiet = light ? UiPaint.mixColor(palette.text(), card, 0.2) : UiPaint.mixColor(palette.mutedText(), card, 0.3);
        // Accents made for dark controls would vanish on a light card.
        int link = light ? UiPaint.mixColor(palette.text(), card, 0.1) : palette.accent();
        int selected = light ? UiPaint.mixColor(palette.focus(), 0xFF000000, 0.6) : palette.focus();
        return new GraphStyle(background, UiPaint.mixColor(background, palette.text(), 0.15), card,
                palette.button() | 0xFF000000, palette.divider() | 0xFF000000, 0x66000000, background,
                palette.divider() | 0xFF000000, palette.text(), palette.mutedText(),
                quiet, link, selected,
                light ? UiPaint.mixColor(palette.warning(), 0xFF000000, 0.35) : palette.warning(), palette.error(), 0xFFFFFFFF, palette.card() | 0xFF000000,
                UiPaint.mixColor(palette.card() | 0xFF000000, 0xFF000000, 0.2));
    }
}
