package com.radaeli.ruilib.client.playground;

import com.radaeli.ruilib.ui.Button;
import com.radaeli.ruilib.ui.Column;
import com.radaeli.ruilib.ui.ContextMenu;
import com.radaeli.ruilib.ui.ContextMenu.Item;
import com.radaeli.ruilib.ui.Label;
import com.radaeli.ruilib.ui.Popover;
import com.radaeli.ruilib.ui.SearchField;
import com.radaeli.ruilib.ui.Select;
import com.radaeli.ruilib.ui.Shortcut;
import com.radaeli.ruilib.ui.UiComponent;
import com.radaeli.ruilib.ui.UiIcons;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The menu and the popover the playground opens, also exercised by the automated validation. */
final class OverlayDemos {
    private OverlayDemos() {
    }

    static List<Item> menuItems(Consumer<String> chosen) {
        List<Item> many = new ArrayList<>();
        for (int i = 1; i <= 24; i++) many.add(item("Entry " + i, chosen));
        return List.of(
                item("Duplicate", chosen).withIcon(UiIcons.PLUS).withShortcut(Shortcut.command(GLFW.GLFW_KEY_D)),
                item("Save as example", chosen).withIcon(UiIcons.SAVE).withShortcut(Shortcut.command(GLFW.GLFW_KEY_S).withShift()),
                item("Paste", chosen).withShortcut(Shortcut.command(GLFW.GLFW_KEY_V))
                        .disabled(Component.literal("Nothing was copied yet")),
                Item.SEPARATOR,
                Item.submenu(Component.literal("Align"), List.of(item("Left", chosen).withIcon(UiIcons.LEFT),
                        item("Right", chosen).withIcon(UiIcons.RIGHT),
                        Item.submenu(Component.literal("More"), List.of(item("Top", chosen), item("Bottom", chosen))))),
                Item.submenu(Component.literal("Long list"), many),
                Item.SEPARATOR,
                item("Delete", chosen).withIcon(UiIcons.CLOSE).withShortcut(Shortcut.key(GLFW.GLFW_KEY_DELETE)));
    }

    private static Item item(String label, Consumer<String> chosen) {
        return Item.action(Component.literal(label), () -> chosen.accept(label));
    }

    static Popover popover(UiComponent anchor, Consumer<String> chosen) {
        Column content = new Column(4);
        content.add(new Label(Component.literal("Follows its anchor")));
        content.add(new SearchField()).setPreferredSize(130, 20);
        content.add(new Select<>(List.of(new Select.Option<>(0, Component.literal("First")),
                new Select.Option<>(1, Component.literal("Second"))), 0, value -> chosen.accept("option " + value)))
                .setPreferredSize(130, 20);
        Popover popover = new Popover(anchor, content);
        content.add(new Button(Component.literal("Done"), popover::close)).setPreferredSize(130, 20);
        return popover;
    }
}
