package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

final class Wanderer implements Supplies {
    private record Bench(String station, int zone, double place, int[] level) {}

    static final double ZONE_WIDTH = 3000;
    static final String AZURE = "Wood_Azure_Trunk";
    private static final String TRUNK = "#Wood_Trunk";
    private static final List<String> KINDS = List.of("Tool_Pickaxe_", "Tool_Hatchet_", "Weapon_Sword_",
        "Weapon_Daggers_", "Weapon_Shortbow_");
    private static final List<String> PIECES = List.of("_Chest", "_Legs", "_Head", "_Hands");

    final Map<String, Integer> bag = new TreeMap<>();
    final Map<String, Integer> gathered = new TreeMap<>();
    final Map<String, Integer> spent = new TreeMap<>();
    final List<Integer> travels = new ArrayList<>(List.of(1));
    final List<String> diary = new ArrayList<>();
    final List<String> faults = new ArrayList<>();
    final Map<String, Integer> kills = new TreeMap<>();
    private final Map<String, Double> crumbs = new HashMap<>();
    private final List<Bench> benches = new ArrayList<>();
    private final GameData data;
    int zone = 1;
    double place = ZONE_WIDTH;
    int crowded;

    Wanderer(GameData data) {
        this.data = data;
    }

    @Override
    public int count(MaterialQuantity material) {
        String key = GameData.key(material);
        return "#Fuel".equals(key) || TRUNK.equals(key)
            ? bag.getOrDefault(TRUNK, 0) + bag.getOrDefault(AZURE, 0) : bag.getOrDefault(key, 0);
    }

    @Override
    public boolean owns(String item) {
        return bag.keySet().stream().anyMatch(owned -> owned.equals(item) || rivals(owned, item));
    }

    private static boolean rivals(String owned, String item) {
        boolean kin = KINDS.stream().anyMatch(kind -> owned.startsWith(kind) && item.startsWith(kind))
            || item.startsWith("Armor_") && owned.startsWith("Armor_")
            && PIECES.stream().anyMatch(piece -> owned.endsWith(piece) && item.endsWith(piece));
        return kin && Goals.tier(owned) >= Goals.tier(item);
    }

    @Override
    public boolean placed(String station) {
        return benches.stream().anyMatch(bench -> bench.station.equals(station)
            && distance(bench) <= Benches.range(station, 1));
    }

    @Override
    public int level(String station) {
        return benches.stream().filter(bench -> bench.station.equals(station))
            .mapToInt(bench -> bench.level[0]).max().orElse(1);
    }

    @Override
    public boolean remote(String station, int tier) {
        return tier > 1 && nearby(station, tier) == null && level(station) >= tier;
    }

    List<String> camps() {
        return benches.stream().map(bench -> bench.station + bench.zone + bench.level[0]).toList();
    }

    void settle(String station, int level) {
        benches.add(new Bench(station, zone, place, new int[] {level}));
    }

    private double distance(Bench bench) {
        return Math.abs(bench.place - place);
    }

    private Bench nearby(String station, int tier) {
        return benches.stream().filter(bench -> bench.station.equals(station)
            && bench.level[0] >= tier && distance(bench) <= Math.min(Satchel.FAR, Benches.range(station, tier))).max(Comparator.comparingInt(bench -> bench.level[0])).orElse(null);
    }

    boolean perform(Step step) {
        return switch (step) {
            case Step.Gather gather -> gather(gather);
            case Step.Hunt hunt -> hunt(hunt);
            case Step.Craft craft -> craft(craft.formula(), 1);
            case Step.Smelt smelt -> smelt(smelt);
            case Step.Upgrade upgrade -> upgrade(upgrade);
            case Step.Place place -> spend(place.item(), 1)
                && benches.add(new Bench(place.station(), zone, this.place, new int[] {1}));
            case Step.Return back -> travel(benches.stream()
                .filter(bench -> bench.station.equals(back.station()) && bench.level[0] >= back.tier())
                .findFirst().orElseThrow().zone, "etabli " + back.station());
            case Step.Collect collect -> true;
            case Step.Seek seek -> false;
        };
    }

    private boolean travel(int target, String reason) {
        if (target != zone) {
            zone = target;
            place = target * ZONE_WIDTH;
            travels.add(zone);
            diary.add("-> zone " + zone + " pour " + reason);
        }
        return true;
    }

    private boolean reach(Set<Integer> zones, String reason) {
        return zones.contains(zone) || !zones.isEmpty() && travel(zones.stream()
            .min(Comparator.comparingInt(place -> Math.abs(place - zone))).orElseThrow(), reason);
    }

    private boolean gather(Step.Gather step) {
        String key = GameData.key(step.material());
        GameData.Vein vein = data.veins.get(key);
        String tool = data.tool(step.material());
        if (vein == null || tool != null && !owns(tool)) {
            faults.add("irrecoltable : " + key + (tool == null ? "" : " sans " + tool));
            return false;
        }
        if (!reach(vein.zones(), key)) {
            return false;
        }
        gain(key, step.missing());
        return true;
    }

    private boolean hunt(Step.Hunt step) {
        String key = GameData.key(step.material());
        List<GameData.Creature> living =
            data.droppers(key).stream().filter(creature -> !creature.zones().isEmpty()).toList();
        Set<Integer> zones = new TreeSet<>();
        living.forEach(creature -> zones.addAll(creature.zones()));
        if (!reach(zones, key)) {
            return false;
        }
        GameData.Creature prey = living.stream().filter(creature -> creature.zones().contains(zone))
            .max(Comparator.comparingDouble(creature -> creature.drops().get(key))).orElseThrow();
        int target = count(step.material()) + step.missing();
        while (count(step.material()) < target) {
            kills.merge(prey.role(), 1, Integer::sum);
            prey.drops().forEach((item, amount) -> {
                double loot = crumbs.merge(item, amount, Double::sum);
                gain(item, (int) loot);
                crumbs.put(item, loot - (int) loot);
            });
        }
        return true;
    }

    private int slots() {
        return bag.entrySet().stream().filter(held -> !held.getKey().startsWith("Armor_")
            && bag.keySet().stream().noneMatch(other -> !other.equals(held.getKey()) && rivals(other, held.getKey())))
            .mapToInt(held -> data.slots(held.getKey(), held.getValue())).sum();
    }

    private void gain(String item, int amount) {
        if (amount > 0) {
            bag.merge(item, amount, Integer::sum);
            gathered.merge(item, amount, Integer::sum);
            crowded = Math.max(crowded, slots());
        }
    }

    private boolean craft(Formula formula, int times) {
        if (formula.station() != null && nearby(formula.station(), formula.tier()) == null) {
            faults.add("fabrique loin de l'etabli : " + formula.output());
            return false;
        }
        for (MaterialQuantity input : formula.inputs()) {
            if (!spend(GameData.key(input), input.getQuantity() * times)) {
                return false;
            }
        }
        bag.merge(formula.output(), formula.quantity() * times, Integer::sum);
        return true;
    }

    private boolean smelt(Step.Smelt smelt) {
        MaterialQuantity fuel = Stoking.fuel(smelt.formula(), smelt.times());
        return (!data.fueled(smelt.formula().station()) || spend(TRUNK, fuel.getQuantity()))
            && craft(smelt.formula(), smelt.times());
    }

    private boolean upgrade(Step.Upgrade upgrade) {
        Bench bench = nearby(upgrade.station(), level(upgrade.station()));
        if (bench == null) {
            faults.add("ameliore loin de l'etabli : " + upgrade.station());
            return false;
        }
        for (MaterialQuantity input : upgrade.inputs()) {
            if (!spend(GameData.key(input), input.getQuantity())) {
                return false;
            }
        }
        bench.level[0]++;
        return true;
    }

    private boolean spend(String item, int amount) {
        int azure = TRUNK.equals(item) ? Math.min(amount, Math.max(0, amount - bag.getOrDefault(TRUNK, 0))) : 0;
        if (azure > 0) {
            faults.add("bois d'Azur depense comme bois ordinaire : " + azure);
            return spend(AZURE, azure) && spend(TRUNK, amount - azure);
        }
        if (amount > 0 && bag.getOrDefault(item, 0) < amount) {
            faults.add("depense sans avoir : " + amount + " " + item);
            return false;
        }
        if (amount > 0) {
            spent.merge(item, amount, Integer::sum);
            bag.computeIfPresent(item, (key, held) -> held == amount ? null : held - amount);
        }
        return true;
    }

    Map<String, Integer> surplus() {
        Map<String, Integer> surplus = new LinkedHashMap<>();
        gathered.forEach((item, amount) -> {
            if (bag.getOrDefault(item, 0) > 0) {
                surplus.put(item, bag.get(item));
            }
        });
        return surplus;
    }
}
