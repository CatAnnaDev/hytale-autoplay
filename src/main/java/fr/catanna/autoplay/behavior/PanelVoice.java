package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.component.ComponentAccessor;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.hud.HudManager;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.items.Plan;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.logging.Level;
import java.util.stream.Collectors;

public final class PanelVoice implements Voice {
    private static final String MIND = "AutoplayMind";
    private static final String BODY = "AutoplayBody";
    private static final int SHOWN_REASONS = 4;
    private static final int EVENTS = 6;
    private static final int GAUGES = 15;
    private static final int COUNTERS = 9;
    private static final String STATISTICS = "AutoplayStatistics";
    private static final String WHITE = "#ffffff";
    private static final String GOLD = "#ffd27a";
    private static final String BLUE = "#a8c7ff";
    private static final String GREEN = "#7dff9a";
    private static final String ORANGE = "#ffb27a";
    private static final String GRAY = "#9fb0bd";

    private final HytaleLogger logger;
    private final Deque<String> events = new ArrayDeque<>();
    private LinePanel mind;
    private LinePanel body;
    private LinePanel statistics;
    private String now = "";
    private String why = "";
    private String needs = "";
    private String next = "";
    private List<String> agenda = Collections.nCopies(6, "");

    public PanelVoice(HytaleLogger logger) {
        this.logger = logger;
    }

    @Override
    public void say(Self self, String text) {
        if (!text.equals(now)) {
            now = text;
            note("Autoplay: " + text);
        }
    }

    @Override
    public void plan(Self self, Plan plan) {
        why = plan == null ? "" : "POUR      " + chain(plan.reasons());
        needs = plan == null ? "" : "MANQUE    " + plan.needs().stream().map(PanelVoice::need)
            .collect(Collectors.joining("   "));
        next = plan == null || plan.upcoming().isEmpty() ? "" : "ENSUITE   "
            + plan.upcoming().stream().limit(4).map(Names::pretty).collect(Collectors.joining(", "));
    }

    @Override
    public void gauges(Self self, List<String> lines) {
        if (mind == null || !displayed(self)) {
            open(self);
        }
        if (mind == null) {
            return;
        }
        List<String> thoughts = new ArrayList<>(List.of("AUTOPLAY // " + now, agenda.get(0), agenda.get(1), why, needs, next,
            agenda.get(2), agenda.get(3), agenda.get(4), agenda.get(5), "JOURNAL"));
        thoughts.addAll(events);
        mind.write(thoughts);
        body.write(lines);
    }

    @Override
    public void agenda(List<String> lines) {
        agenda = lines;
    }

    @Override
    public void statistics(Self self, List<String> lines) {
        if (statistics != null) {
            statistics.write(lines);
        }
    }

    @Override
    public void note(String text) {
        logger.at(Level.INFO).log("%s", text);
        if (events.size() == EVENTS) {
            events.removeFirst();
        }
        events.addLast("> " + text.replaceFirst("^Autoplay:? ", ""));
    }

    public static void hide(ComponentAccessor<EntityStore> store, Ref<EntityStore> ref, PlayerRef owner) {
        Player player = store.getComponent(ref, Player.getComponentType());
        if (player == null) {
            return;
        }
        HudManager huds = player.getHudManager();
        for (String key : List.copyOf(huds.getCustomHuds().keySet())) {
            if (key.contains("Autoplay")) {
                huds.removeCustomHud(owner, key);
            }
        }
    }

    private boolean displayed(Self self) {
        Player player = self.commands().getComponent(self.ref(), Player.getComponentType());
        return player == null || player.getHudManager().getCustomHuds().get(MIND) == mind;
    }

    private void open(Self self) {
        Player player = self.commands().getComponent(self.ref(), Player.getComponentType());
        if (player == null) {
            return;
        }
        hide(self.commands(), self.ref(), self.player());
        List<String> tints = new ArrayList<>(List.of(WHITE, GOLD, GOLD, GREEN, GREEN, BLUE, ORANGE, WHITE, BLUE, GRAY, GRAY));
        tints.addAll(Collections.nCopies(EVENTS, GRAY));
        mind = new LinePanel(self.player(), MIND, "Left: 20, Top: 90, Width: 620", tints);
        body = new LinePanel(self.player(), BODY, "Right: 20, Top: 90, Width: 330", Collections.nCopies(GAUGES, GREEN));
        player.getHudManager().addCustomHud(self.player(), mind);
        player.getHudManager().addCustomHud(self.player(), body);
        List<String> shades = new ArrayList<>(List.of(WHITE));
        shades.addAll(Collections.nCopies(COUNTERS, BLUE));
        shades.add(WHITE);
        shades.addAll(Collections.nCopies(Statistics.FAVOURITES, GOLD));
        statistics = new LinePanel(self.player(), STATISTICS, "Right: 20, Top: 405, Width: 330", shades);
        player.getHudManager().addCustomHud(self.player(), statistics);
    }

    private static String need(Plan.Need need) {
        String id = need.material().getItemId() == null ? need.material().getResourceTypeId() : need.material().getItemId();
        return "%d/%d %s".formatted(need.owned(), need.material().getQuantity(), Names.pretty(String.valueOf(id)));
    }

    private static String chain(List<String> reasons) {
        return reasons.reversed().stream().limit(SHOWN_REASONS).map(Names::pretty)
            .collect(Collectors.joining(" > "));
    }
}
