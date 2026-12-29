package fr.catanna.autoplay.trial;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.fluid.Fluid;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.block.BlockModule;
import com.hypixel.hytale.server.core.modules.block.components.ItemContainerBlock;
import com.hypixel.hytale.server.core.prefab.PrefabStore;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.BlockOperations;
import com.hypixel.hytale.server.core.universe.world.chunk.section.FluidSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import java.util.List;
import org.joml.Vector3i;

final class Props {
    static final int GROUND = 64;

    private interface Spot {
        void set(int x, int y, int z);
    }

    private final World world;

    Props(World world) {
        this.world = world;
    }

    void place(List<String> cue) {
        switch (cue.getFirst()) {
            case "block" -> set(at(cue, 1), cue.get(4));
            case "fill" -> each(cue, (x, y, z) -> set(new Vector3i(x, y, z), cue.get(7)));
            case "fluid" -> each(cue, (x, y, z) -> pour(x, y, z, cue.get(7)));
            case "prefab" -> PrefabStore.get().getAssetPrefabFromAnyPack(cue.get(4))
                .placeNoReturn(world, at(cue, 1), world.getEntityStore().getStore());
            case "chest" -> stock(at(cue, 1), cue.subList(4, cue.size()));
            default -> throw new IllegalArgumentException("unknown prop " + cue);
        }
    }

    static Vector3i at(List<String> words, int from) {
        return new Vector3i(Integer.parseInt(words.get(from)), GROUND + Integer.parseInt(words.get(from + 1)),
            Integer.parseInt(words.get(from + 2)));
    }

    private static void each(List<String> cue, Spot spot) {
        Vector3i low = at(cue, 1).min(at(cue, 4));
        Vector3i high = at(cue, 1).max(at(cue, 4));
        for (int y = low.y; y <= high.y; y++) {
            for (int x = low.x; x <= high.x; x++) {
                for (int z = low.z; z <= high.z; z++) {
                    spot.set(x, y, z);
                }
            }
        }
    }

    private Ref<ChunkStore> section(int x, int y, int z) {
        return world.getChunkStore().getChunkSectionReferenceAtBlock(x, y, z);
    }

    private void set(Vector3i place, String name) {
        BlockType block = BlockType.getAssetMap().getAsset(name);
        if (block == null) {
            throw new IllegalArgumentException("unknown block " + name);
        }
        BlockOperations.setBlock(world.getChunkStore(), section(place.x, place.y, place.z), place.x, place.y, place.z,
            BlockType.getAssetMap().getIndex(name), block, 0, 0, 0);
    }

    private void pour(int x, int y, int z, String name) {
        Fluid fluid = Fluid.getAssetMap().getAsset(name);
        if (fluid == null) {
            throw new IllegalArgumentException("unknown fluid " + name);
        }
        world.getChunkStore().getStore().getComponent(section(x, y, z), FluidSection.getComponentType())
            .setFluid(x, y, z, fluid, (byte) fluid.getMaxFluidLevel());
    }

    private void stock(Vector3i place, List<String> goods) {
        set(place, "Furniture_Crude_Chest_Small");
        ItemContainerBlock chest = BlockModule.getComponent(
            ItemContainerBlock.getComponentType(), world, place.x, place.y, place.z);
        for (String good : goods) {
            String[] parts = good.split("=");
            chest.getItemContainer().addItemStack(
                new ItemStack(parts[0], parts.length > 1 ? Integer.parseInt(parts[1]) : 1));
        }
    }
}
