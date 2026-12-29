package fr.catanna.autoplay.world;

import com.hypixel.hytale.builtin.worldgen.biome.Biome;
import com.hypixel.hytale.builtin.worldgen.cave.CaveNodeType;
import com.hypixel.hytale.builtin.worldgen.cave.CaveType;
import com.hypixel.hytale.builtin.worldgen.cave.prefab.CavePrefabContainer;
import com.hypixel.hytale.builtin.worldgen.chunk.ChunkGenerator;
import com.hypixel.hytale.builtin.worldgen.container.CoverContainer;
import com.hypixel.hytale.builtin.worldgen.container.LayerContainer;
import com.hypixel.hytale.builtin.worldgen.container.PrefabContainer;
import com.hypixel.hytale.builtin.worldgen.loader.WorldGenPrefabSupplier;
import com.hypixel.hytale.builtin.worldgen.prefab.unique.UniquePrefabGenerator;
import com.hypixel.hytale.builtin.worldgen.util.BlockFluidEntry;
import com.hypixel.hytale.builtin.worldgen.util.NoiseBlockArray;
import com.hypixel.hytale.builtin.worldgen.zone.Zone;
import com.hypixel.hytale.common.map.IWeightedMap;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

public final class Cartographer {
    private static final String SUFFIX = ".prefab.json";

    private final Gazetteer gazetteer = new Gazetteer();
    private final Manifest.Reader reader = new Manifest.Reader();
    private final Map<Path, Set<Habitat>> sites = new HashMap<>();

    private Cartographer() {}

    public static Gazetteer chart(ChunkGenerator generator, Path file, String edition) throws IOException {
        Gazetteer known = Gazetteer.load(file, edition);
        if (known != null) {
            return known;
        }
        Cartographer cartographer = new Cartographer();
        for (Zone zone : generator.getZonePatternProvider().getZones()) {
            cartographer.survey(zone);
        }
        cartographer.visit();
        cartographer.gazetteer.save(file, edition);
        return cartographer.gazetteer;
    }

    private void survey(Zone zone) {
        Habitat whole = Habitat.whole(zone.name());
        if (zone.caveGenerator() != null) {
            Set<CaveNodeType> seen = Collections.newSetFromMap(new IdentityHashMap<>());
            for (CaveType cave : zone.caveGenerator().getCaveTypes()) {
                descend(cave.getEntryNode(), whole, seen);
            }
        }
        if (zone.uniquePrefabContainer() != null) {
            for (UniquePrefabGenerator unique : zone.uniquePrefabContainer().getGenerators()) {
                raise(unique.getPrefabs(), whole);
            }
        }
        for (Biome biome : zone.biomePatternGenerator().getBiomes()) {
            survey(biome, new Habitat(zone.name(), biome.getName()));
        }
    }

    private void survey(Biome biome, Habitat habitat) {
        if (biome.getCoverContainer() != null) {
            for (CoverContainer.CoverContainerEntry cover : biome.getCoverContainer().getEntries()) {
                for (CoverContainer.CoverContainerEntry.CoverContainerEntryPart part : Fillings.of(cover)) {
                    note(part.getEntry(), habitat);
                }
            }
        }
        LayerContainer layers = biome.getLayerContainer();
        if (layers != null) {
            note(layers.getFilling(), habitat);
            note(layers.getStaticLayers(), habitat);
            note(layers.getDynamicLayers(), habitat);
        }
        if (biome.getPrefabContainer() != null) {
            for (PrefabContainer.PrefabContainerEntry prefab : biome.getPrefabContainer().getEntries()) {
                raise(prefab.getPrefabs(), habitat);
            }
        }
    }

    private void descend(CaveNodeType node, Habitat habitat, Set<CaveNodeType> seen) {
        if (node == null || !seen.add(node)) {
            return;
        }
        if (node.getPrefabContainer() != null) {
            for (CavePrefabContainer.CavePrefabEntry prefab : node.getPrefabContainer().getEntries()) {
                raise(prefab.getPrefabs(), habitat);
            }
        }
        for (BlockFluidEntry filling : Fillings.of(node)) {
            note(filling, habitat);
        }
        for (CaveNodeType.CaveNodeCoverEntry cover : node.getCovers()) {
            for (CaveNodeType.CaveNodeCoverEntry.Entry entry : Fillings.of(cover)) {
                note(entry.getEntry(), habitat);
            }
        }
        for (CaveNodeType.CaveNodeChildEntry child : node.getChildren()) {
            child.getTypes().forEach(next -> descend(next, habitat, seen));
        }
    }

    private void note(LayerContainer.Layer<?>[] layers, Habitat habitat) {
        for (LayerContainer.Layer<?> layer : layers) {
            for (LayerContainer.LayerEntry entry : Fillings.of(layer)) {
                for (NoiseBlockArray.Entry block : entry.getBlockArray().getEntries()) {
                    note(block.getBlockEntry(), habitat);
                }
            }
        }
    }

    private void note(BlockFluidEntry entry, Habitat habitat) {
        BlockType block = entry == null || entry.blockId() == 0
            ? null : BlockType.getAssetMap().getAsset(entry.blockId());
        if (block != null) {
            gazetteer.note(Gazetteer.Kind.BLOCK, block.getId(), habitat);
        }
    }

    private void raise(IWeightedMap<WorldGenPrefabSupplier> prefabs, Habitat habitat) {
        prefabs.forEach(prefab -> sites.computeIfAbsent(prefab.getPath(), key -> new HashSet<>()).add(habitat));
    }

    private void visit() {
        sites.forEach((path, habitats) -> {
            Manifest manifest = read(path);
            for (Habitat habitat : habitats) {
                manifest.blocks().forEach(name -> gazetteer.note(Gazetteer.Kind.BLOCK, name, habitat));
                manifest.troves().forEach(name -> gazetteer.note(Gazetteer.Kind.TROVE, name, habitat));
                manifest.lairs().forEach(name -> gazetteer.note(Gazetteer.Kind.LAIR, name, habitat));
            }
        });
    }

    private Manifest read(Path path) {
        String name = path.getFileName().toString();
        Path file = name.endsWith(SUFFIX) ? path : path.resolveSibling(name + SUFFIX);
        try (InputStream source = Files.newInputStream(file)) {
            return reader.read(source);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
