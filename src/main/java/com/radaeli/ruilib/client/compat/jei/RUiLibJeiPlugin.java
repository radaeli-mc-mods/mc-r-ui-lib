package com.radaeli.ruilib.client.compat.jei;

import com.radaeli.ruilib.platform.UiJeiProperties;
import com.radaeli.ruilib.platform.UiPlatform;
import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.ItemSlot;
import com.radaeli.ruilib.ui.UiComponent;
import com.radaeli.ruilib.ui.UiContainerScreen;
import com.radaeli.ruilib.ui.UiOverlay;
import com.radaeli.ruilib.ui.UiScreen;
import com.radaeli.ruilib.ui.UiView;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Optional JEI bridge: exposes every visible R-Ui Lib ItemSlot as a ghost target and tells JEI which
 * areas the screens use. The slots of a {@link UiContainerScreen} are vanilla ones, which JEI knows.
 */
@JeiPlugin
public final class RUiLibJeiPlugin implements IModPlugin {
    private static final ResourceLocation UID = UiPlatform.id(
            "r_ui_lib", "item_slot_ghost_ingredients");

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiScreenHandler(UiScreen.class, UiJeiProperties::of);
        registration.addGhostIngredientHandler(UiScreen.class, new GhostSlots<UiScreen>());
        registration.addGhostIngredientHandler((Class) UiContainerScreen.class, new GhostSlots());
        registration.addGenericGuiContainerHandler((Class) UiContainerScreen.class,
                new IGuiContainerHandler<UiContainerScreen<?>>() {
                    @Override
                    public List<Rect2i> getGuiExtraAreas(UiContainerScreen<?> screen) {
                        return screen.sideBounds().stream().map(RUiLibJeiPlugin::area).toList();
                    }
                });
    }

    private static Rect2i area(Bounds bounds) {
        return new Rect2i(bounds.x(), bounds.y(), bounds.width(), bounds.height());
    }

    private static final class GhostSlots<T extends Screen & UiView> implements IGhostIngredientHandler<T> {
        @Override
        public <I> List<Target<I>> getTargetsTyped(T screen, ITypedIngredient<I> ingredient, boolean doStart) {
            if (!(ingredient.getIngredient() instanceof ItemStack)) return List.of();

            List<Target<I>> targets = new ArrayList<>();
            List<UiOverlay> overlays = screen.overlays();
            UiComponent activeRoot = !overlays.isEmpty() ? overlays.get(overlays.size() - 1)
                    : screen.modal() == null ? screen.root() : screen.modal();
            activeRoot.visitComponents(component -> {
                if (component instanceof ItemSlot slot && slot.isEnabled()
                        && slot.bounds().width() > 0 && slot.bounds().height() > 0
                        && activeRoot.hitTest(slot.bounds().centerX(), slot.bounds().centerY()) == slot) {
                    targets.add(target(screen, slot));
                }
            });
            return targets;
        }

        private static <I> Target<I> target(UiView screen, ItemSlot slot) {
            return new Target<>() {
                @Override
                public Rect2i getArea() {
                    return area(screen.toGui(slot.bounds()));
                }

                @Override
                public void accept(I acceptedIngredient) {
                    if (acceptedIngredient instanceof ItemStack stack) slot.setItemStack(stack);
                }
            };
        }

        @Override
        public void onComplete() {
        }
    }
}
