package com.radaeli.ruilib.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import org.junit.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.*;

public class RetroPrimitivesTest {

    private static Font stubFont() {
        return new Font(rl -> null, false) {
            @Override
            public int width(FormattedText text) {
                return text.getString().length() * 6;
            }

            @Override
            public int width(String text) {
                return text.length() * 6;
            }
        };
    }

    @Test
    public void paletteConstructorsPreserveAndDefaultAccentText() {
        UiPalette full = new UiPalette(
                1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18);
        assertEquals(18, full.accentText());

        UiPalette recolored = full.withText(100, 200);
        assertEquals(100, recolored.text());
        assertEquals(200, recolored.mutedText());
        assertEquals(18, recolored.accentText());

        UiPalette compat17 = new UiPalette(
                1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17);
        assertEquals(6, compat17.accentText());
        assertEquals(17, compat17.error());

        UiPalette compat13 = new UiPalette(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13);
        assertEquals(6, compat13.accentText());
        assertEquals(0x99000000, compat13.overlay());
        assertEquals(0xFF63C78D, compat13.success());
        assertEquals(0xFFE8B64F, compat13.warning());
        assertEquals(0xFFE56B73, compat13.error());

        assertEquals(0xFF242323, UiTheme.WORKSHOP.palette().accentText());
        assertEquals(0xFF0F172A, UiTheme.DARK.palette().accentText());
        assertEquals(0xFFFFFFFF, UiTheme.LIGHT.palette().accentText());
    }

    @Test
    public void buttonVariantsAndSkinHooksRemainCompatible() {
        assertEquals(5, ButtonVariant.values().length);

        Button button = new Button(Component.literal("Save"), () -> { });
        assertEquals(ButtonVariant.DEFAULT, button.variant());
        assertNull(button.icon());

        assertSame(button, button.setVariant(ButtonVariant.PRIMARY).setIcon(UiIcons.SAVE));
        assertEquals(ButtonVariant.PRIMARY, button.variant());
        assertEquals(UiIcons.SAVE, button.icon());

        button.setIcon(null);
        assertNull(button.icon());
        assertThrows(NullPointerException.class, () -> button.setVariant(null));

        Font font = stubFont();
        UiSize textOnly = new Button(Component.literal("Ok"), () -> { }).measure(font, UiTheme.DARK, 200, 100);
        UiSize withIcon = new Button(Component.literal("Ok"), () -> { }).setIcon(UiIcons.HOME)
                .measure(font, UiTheme.DARK, 200, 100);
        assertTrue(withIcon.width() >= textOnly.width());

        UiPalette dark = UiTheme.DARK.palette();
        assertEquals(dark.text(), UiSkin.DEFAULT.buttonText(UiTheme.DARK, true, false));
        assertEquals(dark.accentText(), UiSkin.DEFAULT.buttonText(UiTheme.DARK, true, true));
        assertEquals(dark.mutedText(), UiSkin.DEFAULT.buttonText(UiTheme.DARK, false, true));

        assertEquals(dark.accentText(), UiSkin.DEFAULT.buttonText(UiTheme.DARK, true, false, ButtonVariant.PRIMARY));
        assertEquals(dark.accentText(), UiSkin.DEFAULT.buttonText(UiTheme.DARK, true, false, ButtonVariant.SUCCESS));
        assertEquals(dark.error(), UiSkin.DEFAULT.buttonText(UiTheme.DARK, true, false, ButtonVariant.DANGER));
        assertEquals(dark.text(), UiSkin.DEFAULT.buttonText(UiTheme.DARK, true, false, ButtonVariant.GHOST));
        assertEquals(dark.mutedText(), UiSkin.DEFAULT.buttonText(UiTheme.DARK, false, false, ButtonVariant.PRIMARY));
        assertEquals(dark.mutedText(), UiSkin.DEFAULT.buttonText(UiTheme.DARK, false, false, ButtonVariant.DANGER));

        AtomicBoolean legacyCalled = new AtomicBoolean();
        UiSkin legacySkin = new UiSkin() {
            @Override
            public boolean button(UiContext c, Bounds b, UiVisualState state) {
                legacyCalled.set(true);
                return true;
            }
        };
        assertTrue(legacySkin.button(null, Bounds.EMPTY, new UiVisualState(true, 0, 0, 0, 0), ButtonVariant.DEFAULT));
        assertTrue(legacyCalled.get());
        assertFalse(legacySkin.button(null, Bounds.EMPTY, new UiVisualState(true, 0, 0, 0, 0), ButtonVariant.PRIMARY));
        assertFalse(legacySkin.card(null, Bounds.EMPTY, new UiVisualState(true, 0, 0, 0, 0)));
        assertFalse(legacySkin.tab(null, Bounds.EMPTY, new UiVisualState(true, 0, 0, 0, 0), true, true));
    }

    @Test
    public void badgeSizingAndStateAreNonInteractive() {
        Badge badge = new Badge(Component.literal("OK"), 0xFF00FF00);
        assertEquals("OK", badge.text().getString());
        assertEquals(0xFF00FF00, badge.color());
        assertEquals(UiTextStyle.SMALL, badge.textStyle());
        assertFalse(badge.isFocusable());
        assertFalse(badge.mouseClicked(0, 0, 0));
        assertFalse(badge.keyPressed(257, 0, 0));

        assertSame(badge, badge.setText(Component.literal("READY")).setColor(0xFF112233).setTextStyle(UiTextStyle.BODY));
        assertEquals("READY", badge.text().getString());
        assertEquals(0xFF112233, badge.color());
        assertEquals(UiTextStyle.BODY, badge.textStyle());

        Font font = stubFont();
        UiSize bodySize = badge.measure(font, UiTheme.DARK, 200, 100);
        assertEquals(UiText.width(font, Component.literal("READY"), UiTheme.DARK, UiTextStyle.BODY) + 10, bodySize.width());
        assertEquals(UiText.height(font, UiTheme.DARK, UiTextStyle.BODY) + 4, bodySize.height());

        badge.setTextStyle(UiTextStyle.SMALL);
        UiSize smallSize = badge.measure(font, UiTheme.DARK, 200, 100);
        assertEquals(UiText.width(font, Component.literal("READY"), UiTheme.DARK, UiTextStyle.SMALL) + 10, smallSize.width());
        assertEquals(UiText.height(font, UiTheme.DARK, UiTextStyle.SMALL) + 4, smallSize.height());
    }

    @Test
    public void panelAndCardConfigureAccentEdge() {
        Panel panel = new Panel(Spacer.fixed(10, 10));
        assertEquals(AccentEdge.NONE, panel.accentEdge());
        assertSame(panel, panel.setAccentStripe(AccentEdge.LEFT, 0xFF123456));
        assertEquals(AccentEdge.LEFT, panel.accentEdge());
        assertEquals(0xFF123456, panel.accentColor());
        assertEquals(2, panel.accentThickness());

        panel.setAccentStripe(AccentEdge.BOTTOM, 0xFF654321, 4);
        assertEquals(AccentEdge.BOTTOM, panel.accentEdge());
        assertEquals(0xFF654321, panel.accentColor());
        assertEquals(4, panel.accentThickness());
        assertThrows(IllegalArgumentException.class, () -> panel.setAccentStripe(AccentEdge.TOP, 0, -1));

        Card card = new Card(Spacer.fixed(10, 10));
        assertEquals(AccentEdge.NONE, card.accentEdge());
        assertSame(card, card.setAccentStripe(AccentEdge.RIGHT, 0xFFABCDEF));
        assertEquals(AccentEdge.RIGHT, card.accentEdge());
        assertEquals(0xFFABCDEF, card.accentColor());
        assertEquals(2, card.accentThickness());

        card.setAccentStripe(AccentEdge.TOP, 0xFF111111, 3);
        assertEquals(AccentEdge.TOP, card.accentEdge());
        assertEquals(0xFF111111, card.accentColor());
        assertEquals(3, card.accentThickness());
        assertThrows(IllegalArgumentException.class, () -> card.setAccentStripe(AccentEdge.LEFT, 0, -1));
    }

    @Test
    public void newIconsHaveCrispSevenBySevenDimensions() {
        Font font = stubFont();
        for (UiIcons icon : new UiIcons[]{UiIcons.HOME, UiIcons.REFRESH, UiIcons.TRANSFER}) {
            assertEquals(7, icon.width(font, UiTheme.DARK));
            assertEquals(7, icon.height(font, UiTheme.DARK));
        }

        Tabs plainTabs = new Tabs().addTab(Component.literal("Home"), Spacer.fixed(10, 10));
        Tabs iconTabs = new Tabs().addTab(Component.literal("Home"), UiIcons.HOME, Spacer.fixed(10, 10));
        assertEquals(plainTabs.measure(font, UiTheme.DARK, 400, 200).width() + 7 + 4,
                iconTabs.measure(font, UiTheme.DARK, 400, 200).width());
    }
}
