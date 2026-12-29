package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.bench.Bench;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.bench.BenchUpgradeRequirement;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.bench.ProcessingBench;
import com.hypixel.hytale.server.core.asset.type.item.config.CraftingRecipe;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.world.Self;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class Almanac implements Lore {
    private final Sources sources;
    private final Spoils spoils;
    private final Codex codex;
    private final Set<String> unfueled = new HashSet<>();
    private final Map<String, Formula> formulas = new HashMap<>();
    private final Map<String, List<Formula>> variants = new HashMap<>();
    private final Map<String, Boolean> hunted = new ConcurrentHashMap<>();
    private final Map<String, Boolean> dropped = new ConcurrentHashMap<>();
    private final Map<String, String> stationItems = new HashMap<>();
    private final Map<String, String> itemStations = new HashMap<>();
    private final Map<String, Bench> benches = new HashMap<>();
    private final List<CraftingRecipe> sealed = new ArrayList<>();
    private Laboratory laboratory;
    private int memories = 1;
    private int learned;
    private volatile boolean enriched;
    private final Map<String, String> tools = new ConcurrentHashMap<>();

    private Almanac(Sources sources, Spoils spoils) {
        this.sources = sources;
        this.spoils = spoils;
        codex = new Codex(sources, spoils);
    }

    public static Almanac compile() {
        Almanac almanac = new Almanac(Sources.scan(), Spoils.scan());
        for (CraftingRecipe recipe : CraftingRecipe.getAssetMap().getAssetMap().values()) {
            Formula formula = Recipes.read(recipe, 1);
            if (formula != null) {
                almanac.adopt(formula);
            } else {
                almanac.sealed.add(recipe);
            }
        }
        almanac.variants.forEach((output, list) -> {
            Formula first = almanac.formulas.get(output);
            list.remove(first);
            list.addFirst(first);
        });
        List.copyOf(almanac.formulas.keySet()).forEach(almanac::furnish);
        almanac.benches.keySet().forEach(almanac::learnAscents);
        return almanac;
    }

    public void study(Self self, Path memory) {
        codex.survey(self.world(), memory);
        if (codex.charted()) {
            enrich();
        }
        Set<String> scrolls = Scrolls.known(self);
        int level = Memoirs.level(self);
        if (level == memories && scrolls.size() == learned) {
            return;
        }
        memories = level;
        learned = scrolls.size();
        sealed.removeIf(recipe -> {
            Formula formula = Recipes.read(recipe, level, scrolls);
            if (formula != null) {
                adopt(formula);
                furnish(formula.output());
            }
            return formula != null;
        });
    }

    synchronized void enrich() {
        if (enriched) {
            return;
        }
        enriched = true;
        hunted.clear();
        Set<String> orphans = new HashSet<>();
        List<Formula> salvages = new ArrayList<>();
        for (CraftingRecipe recipe : CraftingRecipe.getAssetMap().getAssetMap().values()) {
            for (Formula formula : Recipes.salvages(recipe)) {
                MaterialQuantity product = new MaterialQuantity(formula.output(), null, null, 1, null);
                if (orphans.contains(formula.output()) || formulas.get(formula.output()) == null
                    && !gatherable(product) && !huntable(product) && !stashed(product)) {
                    orphans.add(formula.output());
                    salvages.add(formula);
                }
            }
        }
        salvages.forEach(this::adopt);
    }

    private void adopt(Formula formula) {
        formulas.merge(formula.output(), formula,
            (known, found) -> known.station() == null || found.station() != null ? known : found);
        variants.computeIfAbsent(formula.output(), key -> new ArrayList<>()).add(formula);
    }

    private void furnish(String output) {
        Item item = Item.getAssetMap().getAsset(output);
        BlockType block = item == null || !item.hasBlockType()
            ? null : BlockType.getAssetMap().getAsset(item.getBlockId());
        Bench bench = block == null ? null : block.getBench();
        if (bench == null) {
            return;
        }
        stationItems.putIfAbsent(bench.getId(), output);
        benches.putIfAbsent(bench.getId(), bench);
        itemStations.put(output, bench.getId());
        if (bench instanceof ProcessingBench oven && oven.getFuel() == null) {
            unfueled.add(oven.getId());
        }
    }

    private void learnAscents(String station) {
        for (int level = 1; !upgrade(station, level).isEmpty(); level++) {
            Formula ascent = Ascent.formula(this, station, level);
            formulas.put(ascent.output(), ascent);
            variants.put(ascent.output(), List.of(ascent));
        }
    }

    public Sources sources() {
        return sources;
    }

    public Spoils spoils() {
        return spoils;
    }

    public Codex codex() {
        return codex;
    }

    public Laboratory laboratory() {
        if (laboratory == null) {
            laboratory = Laboratory.scan(this);
        }
        return laboratory;
    }

    public int size() {
        return formulas.size();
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
        return itemStations.get(item);
    }

    @Override
    public boolean gatherable(MaterialQuantity material) {
        return !sources.blocksFor(material).isEmpty() && codex.natural(material);
    }

    @Override
    public List<Formula> formulas(String item) {
        return variants.getOrDefault(item, List.of());
    }

    @Override
    public boolean shed(MaterialQuantity material) {
        return dropped.computeIfAbsent(Sources.key(material), key -> !Goals.WOOD.equals(material.getResourceTypeId())
            && sources.blocksFor(material).intStream().anyMatch(Almanac::foliage));
    }

    private static boolean foliage(int block) {
        String id = BlockType.getAssetMap().getAsset(block).getId();
        return id.startsWith("Wood_") && id.contains("_Branch") || id.contains("Leaves");
    }

    @Override
    public boolean huntable(MaterialQuantity material) {
        return hunted.computeIfAbsent(Sources.key(material),
            key -> spoils.worthHunting(material, () -> gatherable(material) ? sources.blocksFor(material).size() : 0));
    }

    @Override
    public boolean built(MaterialQuantity material) {
        String item = material.getItemId();
        return item != null && formulas.containsKey(item)
            && sources.blocksFor(material).contains(BlockType.getAssetMap().getIndex(item));
    }

    @Override
    public boolean stashed(MaterialQuantity material) {
        String item = material.getItemId();
        return item != null && (codex.beyond(material) || !codex.caches(item).isEmpty() || !codex.stalls(item).isEmpty());
    }

    @Override
    public List<MaterialQuantity> price(String item) {
        return codex.caches(item).isEmpty() && !codex.stalls(item).isEmpty()
            ? codex.market().offers(item).getFirst().price() : List.of();
    }

    @Override
    public String scroll(String item) {
        String scroll = Codex.SCROLL + item;
        return Item.getAssetMap().getAsset(scroll) == null ? null : scroll;
    }

    @Override
    public String tool(MaterialQuantity material) {
        String tool = tools.computeIfAbsent(Sources.key(material), key -> Tools.weakest(sources.blocksFor(material)));
        return tool.isEmpty() ? null : tool;
    }

    @Override
    public boolean fueled(String station) {
        return !unfueled.contains(station);
    }

    @Override
    public List<MaterialQuantity> upgrade(String station, int level) {
        Bench bench = benches.get(station);
        BenchUpgradeRequirement cost = bench == null ? null : bench.getUpgradeRequirement(level);
        return cost == null || cost.getInput() == null ? List.of() : List.of(cost.getInput());
    }
}
