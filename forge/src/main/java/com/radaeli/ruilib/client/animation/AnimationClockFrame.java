package com.radaeli.ruilib.client.animation;

import com.radaeli.ruilib.forge.RUiLib;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

/** Moves {@link AnimationClock} before anything of the frame is drawn. */
@EventBusSubscriber(modid = RUiLib.MOD_ID, bus = EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class AnimationClockFrame {
    private AnimationClockFrame() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onFrame(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        AnimationClock.frame(System.nanoTime(), Minecraft.getInstance().isPaused());
    }
}
