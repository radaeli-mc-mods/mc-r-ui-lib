package com.radaeli.ruilib.platform;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.gui.components.EditBox;

public final class UiPlatform {
    private UiPlatform() { }
    /** True when the loader reports the mod as loaded; false before the mod list exists (unit tests). */
    public static boolean isModLoaded(String modId) {
        net.minecraftforge.fml.ModList mods = net.minecraftforge.fml.ModList.get();
        return mods != null && mods.isLoaded(modId);
    }
    public static void icon(GuiGraphics g, ResourceLocation texture,int x,int y,int u,int v,int w,int h,int tw,int th,int color){
        g.setColor(((color>>16)&255)/255f,((color>>8)&255)/255f,(color&255)/255f,(color>>>24)/255f);
        try { g.blit(texture,x,y,u,v,w,h,tw,th); } finally { g.setColor(1,1,1,1); }
    }
    public static ResourceLocation id(String namespace, String path) { return ResourceLocation.tryParse(namespace + ":" + path); }
    public static void tickEditor(EditBox editor) { editor.tick(); }
    public static boolean scroll(UiPlatformScreen screen, double x, double y, double delta) {
        return screen.mouseScrolled(x, y, delta);
    }
    /** Draws solid quads in one batch: eight numbers, x and y of each corner, and one color per quad. */
    public static void quads(GuiGraphics graphics, float[] corners, int[] colors, int count) {
        org.joml.Matrix4f pose = graphics.pose().last().pose();
        com.mojang.blaze3d.vertex.VertexConsumer buffer =
                graphics.bufferSource().getBuffer(net.minecraft.client.renderer.RenderType.gui());
        for (int quad = 0; quad < count; quad++) {
            for (int corner = 0; corner < 4; corner++) {
                int at = quad * 8 + corner * 2;
                buffer.vertex(pose, corners[at], corners[at + 1], 0).color(colors[quad]).endVertex();
            }
        }
        graphics.flush();
    }
    public static void outline(GuiGraphics graphics, int x, int y, int width, int height, int color) {
        graphics.renderOutline(x, y, width, height, color);
    }
}
