package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

final class GameData implements Lore {
    record Creature(String role, boolean wild, Set<Integer> zones, Map<String, Double> drops) {}

    record Vein(int blocks, int quality, Set<Integer> zones) {}

    final Map<String, Vein> veins = new HashMap<>();
    final List<Creature> creatures = new ArrayList<>();
    private final Map<String, Formula> formulas = new LinkedHashMap<>();
    private final Map<String, String> stationItems = new HashMap<>();
    private final Map<String, List<List<MaterialQuantity>>> upgrades = new HashMap<>();
    private final Map<String, Integer> picks = new HashMap<>();
    private final Map<String, Integer> stacks = new HashMap<>();
    private final Set<String> fueled = new HashSet<>();

    static GameData load() {
        GameData data = new GameData();
        try (BufferedReader lines = new BufferedReader(new InputStreamReader(
            GameData.class.getResourceAsStream("/progression.tsv"), StandardCharsets.UTF_8))) {
            lines.lines().map(line -> line.split("\t")).forEach(data::learn);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
        data.stationItems.keySet().forEach(station -> {
            for (int level = 1; !data.upgrade(station, level).isEmpty(); level++) {
                Formula ascent = Ascent.formula(data, station, level);
                data.formulas.put(ascent.output(), ascent);
            }
        });
        return data;
    }

    private void learn(String[] words) {
        switch (words[0]) {
            case "recipe" -> formulas.put(words[1], new Formula(words[1], Integer.parseInt(words[2]),
                "-".equals(words[3]) ? null : words[3], "Processing".equals(words[4]), materials(words[7]), null,
                Integer.parseInt(words[5])));
            case "bench" -> {
                stationItems.put(words[2], words[1]);
                upgrades.put(words[2], Arrays.stream(words[4].split("\\|")).map(GameData::materials).toList());
                if ("fuel".equals(words[3])) {
                    fueled.add(words[2]);
                }
            }
            case "block" -> veins.put(words[1],
                new Vein(Integer.parseInt(words[2]), Integer.parseInt(words[3]), zones(words[4])));
            case "game" -> creatures.add(
                new Creature(words[1], "wild".equals(words[2]), zones(words[3]), drops(words[4])));
            case "stack" -> stacks.put(words[1], Integer.parseInt(words[2]));
            case "pick" -> picks.put(words[1], Integer.parseInt(words[2]));
            default -> throw new IllegalStateException(words[0]);
        }
    }

    private static Set<Integer> zones(String text) {
        Set<Integer> zones = new TreeSet<>();
        if (!"-".equals(text)) {
            Arrays.stream(text.split(",")).map(Integer::parseInt).forEach(zones::add);
        }
        return zones;
    }

    private static Map<String, Double> drops(String text) {
        Map<String, Double> drops = new LinkedHashMap<>();
        for (String word : text.split(" ")) {
            drops.put(word.substring(0, word.indexOf(':')), Double.parseDouble(word.substring(word.indexOf(':') + 1)));
        }
        return drops;
    }

    private static List<MaterialQuantity> materials(String text) {
        return Arrays.stream(text.split(" ")).map(word -> {
            String name = word.substring(0, word.indexOf(':'));
            int quantity = Integer.parseInt(word.substring(word.indexOf(':') + 1));
            return name.startsWith("#") ? new MaterialQuantity(null, name.substring(1), null, quantity, null)
                : new MaterialQuantity(name, null, null, quantity, null);
        }).toList();
    }

    static String key(MaterialQuantity material) {
        return material.getItemId() == null ? "#" + material.getResourceTypeId() : material.getItemId();
    }

    int slots(String item, int amount) {
        boolean gear = item.startsWith("Tool_") || item.startsWith("Weapon_") || item.startsWith("Armor_");
        return Math.ceilDiv(amount, stacks.getOrDefault(item, gear ? 1 : 100));
    }

    List<Creature> droppers(String item) {
        return creatures.stream().filter(creature -> creature.drops.containsKey(item)).toList();
    }

    Set<String> items() {
        Set<String> items = new TreeSet<>();
        formulas.values().forEach(formula -> formula.inputs().forEach(input -> items.add(key(input))));
        items.removeAll(formulas.keySet());
        return items;
    }

    @Override
    public Formula formula(String item) {
        return formulas.get(item);
    }

    @Override
    public String stationItem(String station) {
        return stationItems.get(station);
    }

    @Override
    public String stationOf(String item) {
        return stationItems.entrySet().stream().filter(entry -> entry.getValue().equals(item))
            .map(Map.Entry::getKey).findFirst().orElse(null);
    }

    @Override
    public boolean gatherable(MaterialQuantity material) {
        return veins.containsKey(key(material));
    }

    @Override
    public boolean huntable(MaterialQuantity material) {
        List<Creature> droppers = droppers(key(material));
        Vein vein = veins.get(key(material));
        return droppers.stream().anyMatch(Creature::wild)
            || !droppers.isEmpty() && droppers.size() > (vein == null ? 0 : vein.blocks);
    }

    @Override
    public List<MaterialQuantity> upgrade(String station, int level) {
        List<List<MaterialQuantity>> costs = upgrades.getOrDefault(station, List.of());
        return level > costs.size() ? List.of() : costs.get(level - 1);
    }

    @Override
    public String tool(MaterialQuantity material) {
        Vein vein = veins.get(key(material));
        return vein == null || vein.quality == 0 ? null : Goals.PICKAXES.stream()
            .filter(pickaxe -> picks.get(pickaxe) >= vein.quality).findFirst().orElse(null);
    }

    @Override
    public boolean fueled(String station) {
        return fueled.contains(station);
    }
}
