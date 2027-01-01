package com.radaeli.ruilib.client.animation;

import com.radaeli.ruilib.neoforge.RUiLib;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/** Moves {@link AnimationClock} before anything of the frame is drawn. */
@EventBusSubscriber(modid = RUiLib.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
final class AnimationClockFrame {
    private AnimationClockFrame() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onFrame(RenderFrameEvent.Pre event) {
        AnimationClock.frame(System.nanoTime(), Minecraft.getInstance().isPaused());
    }
}
