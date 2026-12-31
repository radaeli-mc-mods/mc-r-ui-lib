package com.radaeli.ruilib.client.playground;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.NativeImage;
import com.radaeli.ruilib.ui.UiComponent;
import com.radaeli.ruilib.ui.UiScreen;
import com.radaeli.ruilib.ui.UiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.io.InputStreamReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Pictures of every bundled layout, to compare two versions of the library pixel by pixel. */
final class UiLayoutShots extends UiScreen {
    private final Path file;
    private boolean taken;

    private UiLayoutShots(UiComponent root, UiTheme theme, Path file) {
        super(Component.literal("Layout picture"), root, theme);
        this.file = file;
    }

    static UiLayoutShots of(String layout, UiTheme theme, Path file) {
        try (var stream = UiLayoutShots.class.getResourceAsStream("/assets/r_ui_lib/playground/layouts/" + layout + ".json")) {
            var document = new Gson().fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), PlaygroundDocument.class);
            document.normalize();
            return new UiLayoutShots(PlaygroundComponentFactory.build(document.root,
                    PlaygroundComponentFactory.newComponentMap(), node -> { }, (node, value) -> { }), theme, file);
        } catch (IOException error) {
            throw new IllegalStateException(error);
        }
    }

    boolean taken() { return taken; }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, -1000, -1000, 0);
        if (taken) return;
        save(graphics, file).close();
        taken = true;
    }

    static NativeImage save(GuiGraphics graphics, Path file) {
        graphics.flush();
        NativeImage image = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget());
        try {
            Files.createDirectories(file.getParent());
            image.writeToFile(file);
        } catch (IOException error) {
            throw new IllegalStateException(error);
        }
        return image;
    }
}
