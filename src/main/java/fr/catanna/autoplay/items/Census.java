package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.spawning.assets.spawns.config.RoleSpawnParameters;
import com.hypixel.hytale.server.spawning.assets.spawns.config.WorldNPCSpawn;
import fr.catanna.autoplay.world.Habitat;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

public final class Census {
    public record Report(int items, int reachable, int planned, Map<String, List<String>> blocked) {}

    private static final int SHOWN = 6;
    public static final Supplies EMPTY = new Supplies() {
        @Override
        public int count(MaterialQuantity material) {
            return 0;
        }

        @Override
        public boolean owns(String item) {
            return false;
        }

        @Override
        public boolean placed(String station) {
            return false;
        }
    };

    private final Almanac almanac;
    private final Set<String> roaming;
    private final Map<String, List<Way>> ways = new HashMap<>();
    private final Set<String> reached = new HashSet<>();

    private Census(Almanac almanac) {
        this.almanac = almanac;
        roaming = roaming();
        Item.getAssetMap().getAssetMap().keySet().forEach(item -> ways.put(item, almanac.codex().ways(item)));
        spread();
    }

    public static Report write(Almanac almanac, Path file) throws IOException {
        almanac.enrich();
        Census census = new Census(almanac);
        Map<String, List<String>> blocked = new TreeMap<>();
        int planned = 0;
        try (BufferedWriter writer = Files.newBufferedWriter(file)) {
            for (String item : new TreeSet<>(census.ways.keySet())) {
                boolean reachable = census.reached.contains(item);
                Plan plan = reachable ? new Planner(almanac, EMPTY).acquire(item, 1) : null;
                planned += plan == null ? 0 : 1;
                String verdict = !reachable ? census.reason(item) : plan != null ? "ok"
                    : almanac.codex().lock(item).isEmpty() ? "sans plan" : "attend " + almanac.codex().lock(item);
                if (!"ok".equals(verdict)) {
                    blocked.computeIfAbsent(verdict, key -> new ArrayList<>()).add(item);
                }
                writer.write(item + "\t" + verdict + "\t" + (plan == null ? "-" : plan.step()) + "\t"
                    + census.ways.get(item).stream().map(Census::brief).collect(Collectors.joining(" | ")));
                writer.newLine();
            }
        }
        return new Report(census.ways.size(), census.reached.size(), planned, blocked);
    }

    private static Set<String> roaming() {
        Set<String> roles = new HashSet<>();
        for (WorldNPCSpawn spawn : WorldNPCSpawn.getAssetMap().getAssetMap().values()) {
            for (RoleSpawnParameters creature : spawn.getNPCs() == null
                ? RoleSpawnParameters.EMPTY_ARRAY : spawn.getNPCs()) {
                roles.add(creature.getId());
            }
        }
        return roles;
    }

    private void spread() {
        boolean grown = true;
        while (grown) {
            grown = false;
            for (Map.Entry<String, List<Way>> entry : ways.entrySet()) {
                if (!reached.contains(entry.getKey()) && entry.getValue().stream().anyMatch(this::open)) {
                    reached.add(entry.getKey());
                    grown = true;
                }
            }
        }
    }

    private boolean open(Way way) {
        return switch (way.kind()) {
            case CRAFT, SMELT, SALVAGE -> unlocked(way) && stationed(way) && affordable(way);
            case HUNT -> way.found() || roaming.contains(way.source());
            case TRADE -> way.found() && affordable(way);
            case BREAK, TROVE -> way.found();
        };
    }

    private boolean unlocked(Way way) {
        int scroll = way.lock().indexOf(Codex.SCROLL);
        return scroll < 0 || reached.contains(way.lock().substring(scroll));
    }

    private boolean stationed(Way way) {
        String station = way.source().substring(0, way.source().lastIndexOf(' '));
        String bench = almanac.stationItem(station);
        return Formula.HANDMADE.equals(station) || bench != null && reached.contains(bench);
    }

    private boolean affordable(Way way) {
        return way.cost().stream().allMatch(need -> need.getItemId() != null ? reached.contains(need.getItemId())
            : reached.stream().anyMatch(item -> Codex.fits(need, item)));
    }

    private String reason(String item) {
        List<Way> found = ways.get(item);
        if (found.isEmpty()) {
            return "aucune source dans le jeu";
        }
        Set<Way.Kind> kinds = EnumSet.noneOf(Way.Kind.class);
        found.forEach(way -> kinds.add(way.kind()));
        return "bloque " + kinds;
    }

    public static String brief(Way way) {
        Set<Integer> zones = way.places().stream().map(Habitat::rank).collect(Collectors.toCollection(TreeSet::new));
        String cost = way.cost().stream().limit(SHOWN).map(need -> need.getQuantity() + " "
            + (need.getItemId() == null ? need.getResourceTypeId() : need.getItemId())).collect(Collectors.joining("+"));
        return way.kind() + ":" + way.source() + (cost.isEmpty() ? "" : " <- " + cost)
            + (zones.isEmpty() ? "" : " z" + zones) + (way.open() ? "" : " [" + way.lock() + "]");
    }
}
