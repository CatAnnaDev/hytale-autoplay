package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.entity.entities.player.hud.CustomUIHud;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import java.util.Arrays;
import java.util.List;

final class LinePanel extends CustomUIHud {
    private static final int LINE_HEIGHT = 19;
    private static final int PADDING = 10;

    private final String anchor;
    private final List<String> colors;
    private final String[] shown;

    LinePanel(PlayerRef player, String key, String anchor, List<String> colors) {
        super(player, key);
        this.anchor = anchor;
        this.colors = colors;
        shown = new String[colors.size()];
        Arrays.fill(shown, "");
    }

    void write(List<String> lines) {
        UICommandBuilder commands = new UICommandBuilder();
        boolean changed = false;
        for (int index = 0; index < shown.length; index++) {
            String line = index < lines.size() ? lines.get(index) : "";
            if (!line.equals(shown[index])) {
                shown[index] = line;
                commands.set(selector(index), line);
                changed = true;
            }
        }
        if (changed) {
            update(false, commands);
        }
    }

    @Override
    protected void build(UICommandBuilder commands) {
        StringBuilder layout = new StringBuilder("Group {\n  Anchor: (").append(anchor).append(", Height: ")
            .append(colors.size() * LINE_HEIGHT + 2 * PADDING).append(");\n  Background: #050b12(0.55);\n")
            .append("  Padding: (Horizontal: 12, Vertical: ").append(PADDING).append(");\n  LayoutMode: Top;\n");
        for (int index = 0; index < shown.length; index++) {
            layout.append("  Label #").append(name(index)).append(" { Anchor: (Height: ").append(LINE_HEIGHT)
                .append("); Style: (FontSize: 13, TextColor: ").append(colors.get(index)).append("); Text: \"\"; }\n");
        }
        commands.appendInline(null, layout.append("}\n").toString());
        for (int index = 0; index < shown.length; index++) {
            commands.set(selector(index), shown[index]);
        }
    }

    private String name(int index) {
        return getKey() + "Line" + index;
    }

    private String selector(int index) {
        return "#" + name(index) + ".Text";
    }
}
