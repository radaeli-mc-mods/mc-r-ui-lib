package com.radaeli.ruilib.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;

/** Vanilla-backed item icon and tooltip rendering for toolkit components. */
public final class ItemRenderer {
    private ItemRenderer() {
    }

    public static void render(UiContext context, ItemStack stack, int x, int y) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(stack, "stack");
        if (stack.isEmpty()) return;
        context.graphics().renderItem(stack, x, y);
        context.graphics().renderItemDecorations(context.font(), stack, x, y);
    }

    public static void renderTooltip(UiContext context, ItemStack stack) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(stack, "stack");
        if (!stack.isEmpty()) {
            PoseStack pose = context.graphics().pose();
            UiTransform transform = UiTransform.of(pose);
            if (transform.isIdentity()) {
                context.graphics().renderTooltip(context.font(), stack,
                        (int) context.mouseX(), (int) context.mouseY());
                return;
            }
            // Vanilla keeps its tooltip inside the GUI-scaled window, so it is drawn at that scale.
            pose.pushPose();
            try {
                pose.translate(-transform.x() / transform.scale(), -transform.y() / transform.scale(), 0);
                float undo = (float) (1 / transform.scale());
                pose.scale(undo, undo, undo);
                context.graphics().renderTooltip(context.font(), stack,
                        (int) transform.toOuterX(context.mouseX()), (int) transform.toOuterY(context.mouseY()));
            } finally {
                pose.popPose();
            }
        }
    }
}
