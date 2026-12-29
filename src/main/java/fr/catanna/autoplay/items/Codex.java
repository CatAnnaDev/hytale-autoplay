package fr.catanna.autoplay.items;

import com.hypixel.hytale.builtin.crafting.component.CraftingManager;
import com.hypixel.hytale.builtin.worldgen.chunk.ChunkGenerator;
import com.hypixel.hytale.common.util.java.ManifestUtil;
import com.hypixel.hytale.protocol.BenchRequirement;
import com.hypixel.hytale.protocol.BenchType;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.item.config.CraftingRecipe;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.spawning.assets.spawnmarker.config.SpawnMarker;
import fr.catanna.autoplay.world.Cartographer;
import fr.catanna.autoplay.world.Gazetteer;
import fr.catanna.autoplay.world.Habitat;
import it.unimi.dsi.fastutil.ints.IntIterator;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public final class Codex {
    static final String SCROLL = "Recipe_";
    private static final String FILE = "gazetteer.tsv";
    private static final String KNOWLEDGE = "parchemin ";
    private static final String MEMORIES = "souvenirs niveau ";

    private final Sources sources;
    private final Spoils spoils;
    private final Troves troves = Troves.scan();
    private final Market market = Market.scan();
    private final Map<String, Set<String>> markers = new HashMap<>();
    private final Map<String, List<Way>> recipes = new HashMap<>();
    private final Map<String, Set<Habitat>> known = new ConcurrentHashMap<>();
    private final Map<String, Boolean> prizes = new ConcurrentHashMap<>();
    private final Set<String> consumed = new HashSet<>();
    private volatile Gazetteer gazetteer = Gazetteer.blank();
    private CompletableFuture<Void> survey;

    Codex(Sources sources, Spoils spoils) {
        this.sources = sources;
        this.spoils = spoils;
        SpawnMarker.getAssetMap().getAssetMap().values().forEach(marker -> {
            if (marker.getWeightedConfigurations() != null) {
                marker.getWeightedConfigurations().forEach(spawn ->
                    markers.computeIfAbsent(spawn.getNpc(), key -> new HashSet<>()).add(marker.getId()));
            }
        });
        CraftingRecipe.getAssetMap().getAssetMap().values().forEach(this::learn);
    }

    public synchronized CompletableFuture<Void> survey(World world, Path folder) {
        if (survey == null && world.getChunkStore().getGenerator() instanceof ChunkGenerator generator) {
            survey = CompletableFuture.runAsync(() -> {
                try {
                    gazetteer = Cartographer.chart(generator, folder.resolve(FILE), ManifestUtil.getImplementationVersion()
                        + " " + ManifestUtil.getImplementationRevisionId());
                    known.clear();
                    prizes.clear();
                } catch (IOException failure) {
                    throw new UncheckedIOException(failure);
                }
            });
        }
        return survey == null ? CompletableFuture.completedFuture(null) : survey;
    }

    public Market market() {
        return market;
    }

    public Gazetteer gazetteer() {
        return gazetteer;
    }

    public boolean charted() {
        return gazetteer.size() > 0;
    }

    public Set<Habitat> habitats(MaterialQuantity material) {
        return known.computeIfAbsent(Sources.key(material), key -> {
            Set<Habitat> places = new HashSet<>(ground(material));
            spoils.rolesFor(material).forEach(role -> places.addAll(lairs(role)));
            if (material.getItemId() != null) {
                places.addAll(caches(material.getItemId()));
            }
            return Set.copyOf(places);
        });
    }

    public boolean abroad(MaterialQuantity material, int zone) {
        Set<Habitat> places = habitats(material);
        return !places.isEmpty() && places.stream().noneMatch(place -> place.rank() == zone);
    }

    public boolean beyond(MaterialQuantity material) {
        return material.getItemId() != null && troves.holding(material.getItemId()).stream().anyMatch(Troves::beyond);
    }

    public boolean prized(String item) {
        return charted() && consumed.contains(item) && prizes.computeIfAbsent(item,
            key -> ground(new MaterialQuantity(key, null, null, 1, null)).isEmpty());
    }

    boolean natural(MaterialQuantity material) {
        return !charted() || !ground(material).isEmpty();
    }

    public Set<Habitat> lairs(String role) {
        return gazetteer.of(Gazetteer.Kind.LAIR, markers.getOrDefault(role, Set.of()));
    }

    Set<Habitat> caches(String item) {
        Set<Habitat> places = new HashSet<>(gazetteer.of(Gazetteer.Kind.TROVE, troves.holding(item)));
        troves.chests(item).forEach(chest -> places.addAll(standing(chest)));
        return places;
    }

    public Set<Habitat> stalls(String item) {
        Set<Habitat> places = new HashSet<>();
        market.offers(item).forEach(offer -> places.addAll(lairs(offer.shop())));
        return places;
    }

    public List<Way> ways(String item) {
        MaterialQuantity material = new MaterialQuantity(item, null, null, 1, null);
        List<Way> ways = new ArrayList<>(recipes.getOrDefault(item, List.of()));
        for (IntIterator blocks = sources.blocksFor(material).iterator(); blocks.hasNext(); ) {
            String block = BlockType.getAssetMap().getAsset(blocks.nextInt()).getId();
            Set<Habitat> places = standing(block);
            if (!places.isEmpty()) {
                ways.add(new Way(Way.Kind.BREAK, block, List.of(), places, Way.OPEN));
            }
        }
        for (String role : spoils.rolesFor(material)) {
            ways.add(new Way(Way.Kind.HUNT, role, List.of(), lairs(role), Way.OPEN));
        }
        for (String table : troves.holding(item)) {
            ways.add(new Way(Way.Kind.TROVE, table, List.of(), gazetteer.of(Gazetteer.Kind.TROVE, table), Way.OPEN));
        }
        for (Market.Offer offer : market.offers(item)) {
            ways.add(new Way(Way.Kind.TRADE, offer.shop(), offer.price(), lairs(offer.shop()), Way.OPEN));
        }
        return ways;
    }

    public String lock(String item) {
        return recipes.getOrDefault(item, List.of()).stream().map(Way::lock).filter(lock -> !lock.isEmpty())
            .findFirst().orElse(Way.OPEN);
    }

    private Set<Habitat> ground(MaterialQuantity material) {
        Set<Habitat> places = new HashSet<>();
        for (IntIterator blocks = sources.blocksFor(material).iterator(); blocks.hasNext(); ) {
            places.addAll(standing(BlockType.getAssetMap().getAsset(blocks.nextInt()).getId()));
        }
        return places;
    }

    private Set<Habitat> standing(String block) {
        Set<Habitat> direct = gazetteer.of(Gazetteer.Kind.BLOCK, block);
        Set<String> tables = troves.placing(block);
        if (tables.isEmpty()) {
            return direct;
        }
        Set<Habitat> places = new HashSet<>(direct);
        places.addAll(gazetteer.of(Gazetteer.Kind.TROVE, tables));
        return places;
    }

    private void learn(CraftingRecipe recipe) {
        if (recipe.getInput() == null || recipe.getInput().length == 0 || recipe.getBenchRequirement() == null) {
            return;
        }
        if (Arrays.stream(recipe.getBenchRequirement()).anyMatch(bench -> kind(bench) != Way.Kind.SALVAGE)) {
            Arrays.stream(recipe.getInput()).map(MaterialQuantity::getItemId).filter(item -> item != null)
                .forEach(consumed::add);
        }
        Set<String> outputs = new HashSet<>();
        if (recipe.getPrimaryOutput() != null && recipe.getPrimaryOutput().getItemId() != null) {
            outputs.add(recipe.getPrimaryOutput().getItemId());
        }
        if (recipe.getOutputs() != null) {
            Arrays.stream(recipe.getOutputs()).map(MaterialQuantity::getItemId).filter(item -> item != null)
                .forEach(outputs::add);
        }
        for (String output : outputs) {
            for (BenchRequirement bench : recipe.getBenchRequirement()) {
                recipes.computeIfAbsent(output, key -> new ArrayList<>()).add(new Way(kind(bench),
                    bench.id + " " + Math.max(1, bench.requiredTierLevel), List.of(recipe.getInput()), Set.of(),
                    lock(recipe, output)));
            }
        }
    }

    private static Way.Kind kind(BenchRequirement bench) {
        return bench.id.contains(Recipes.SALVAGE) ? Way.Kind.SALVAGE
            : bench.type == BenchType.Processing ? Way.Kind.SMELT : Way.Kind.CRAFT;
    }

    private static String lock(CraftingRecipe recipe, String output) {
        return recipe.isKnowledgeRequired() ? KNOWLEDGE + SCROLL + output
            : recipe.getRequiredMemoriesLevel() > 1 ? MEMORIES + recipe.getRequiredMemoriesLevel() : Way.OPEN;
    }

    static boolean fits(MaterialQuantity need, String item) {
        return need.getItemId() != null ? need.getItemId().equals(item)
            : Item.getAssetMap().getAsset(item) != null && CraftingManager.matches(need, new ItemStack(item));
    }
}
