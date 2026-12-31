package com.radaeli.ruilib.ui.graph;

import com.radaeli.ruilib.ui.UiIcon;
import net.minecraft.network.chat.Component;

import java.util.Objects;

/**
 * Something the player can add, in a {@link NodePicker} or a {@link NodePalette}. Choices do not change; each
 * {@code with} returns another one.
 *
 * @param id       tells the choice apart, also in the list of recent ones
 * @param category heading it goes under
 * @param detail   quiet text on the right, or empty
 * @param icon     or null
 * @param status   light of a device, or null
 * @param keywords more words the search finds it by
 */
public record NodeChoice(String id, Component label, Component category, Component detail, UiIcon icon, int color,
                         GraphNode.Status status, String keywords) {
    public NodeChoice {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(detail, "detail");
        Objects.requireNonNull(keywords, "keywords");
    }

    public static NodeChoice of(String id, Component label, Component category) {
        return new NodeChoice(id, label, category, Component.empty(), null, 0, null, "");
    }

    public NodeChoice withDetail(Component detail) { return new NodeChoice(id, label, category, detail, icon, color, status, keywords); }

    public NodeChoice withIcon(UiIcon icon, int color) { return new NodeChoice(id, label, category, detail, icon, color, status, keywords); }

    public NodeChoice withStatus(GraphNode.Status status) { return new NodeChoice(id, label, category, detail, icon, color, status, keywords); }

    public NodeChoice withKeywords(String keywords) { return new NodeChoice(id, label, category, detail, icon, color, status, keywords); }
}
