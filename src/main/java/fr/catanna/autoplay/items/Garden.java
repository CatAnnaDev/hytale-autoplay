package fr.catanna.autoplay.items;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import com.hypixel.hytale.server.core.universe.world.chunk.BlockOperations;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkGrid;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import fr.catanna.autoplay.world.Self;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.List;
import java.util.Set;
import org.joml.Vector3i;

public final class Garden {
    public static final String BENCH = "Farmingbench";
    public static final String HOE = "Tool_Hoe_Crude";
    public static final String DIRT = "Soil_Dirt";
    public static final String SEED = "Plant_Seeds_Lettuce";
    public static final MaterialQuantity SEEDS = new MaterialQuantity(SEED, null, null, 1, null);
    public static final MaterialQuantity ESSENCE = new MaterialQuantity("Ingredient_Life_Essence", null, null, 1, null);
    public static final MaterialQuantity VEGETABLES = new MaterialQuantity(null, "Vegetables", null, 1, null);
    public static final MaterialQuantity BERRIES =
        new MaterialQuantity("Plant_Fruit_Berries_Red", null, null, 1, null);

    private static final String HOES = "Tool_Hoe_";
    private static final String CROP = "Plant_Crop_Lettuce_Block";
    private static final String TILLED = "Soil_Dirt_Tilled";
    private static final Set<String> ARABLE = Set.of("Soil_Dirt", "Soil_Dirt_Burnt", "Soil_Dirt_Cold", "Soil_Dirt_Dry",
        "Soil_Grass", "Soil_Grass_Burnt", "Soil_Grass_Cold", "Soil_Grass_Deep", "Soil_Grass_Dry", "Soil_Grass_Full",
        "Soil_Grass_Sunny", "Soil_Leaves", "Soil_Mud", "Soil_Mud_Dry", "Soil_Needles", "Soil_Pathway");
    private static final int CHANGE_SETTINGS = 256;
    private static final int KEPT_ESSENCE = 40;
    private static final int KEPT_SEEDS = 9;
    private static final int KEPT_GREENS = 12;

    private Garden() {}

    public static List<Thrift.Want> wants() {
        return List.of(new Thrift.Want(ESSENCE.getItemId()::equals, KEPT_ESSENCE),
            new Thrift.Want(SEED::equals, KEPT_SEEDS),
            new Thrift.Want(Garden::crop, KEPT_GREENS));
    }

    public static boolean equipped(Self self) {
        ItemContainer bag = Satchel.of(self);
        for (short slot = 0; slot < bag.getCapacity(); slot++) {
            if (usable(bag.getItemStack(slot))) {
                return true;
            }
        }
        return false;
    }

    private static boolean usable(ItemStack stack) {
        return !ItemStack.isEmpty(stack) && stack.getItemId().startsWith(HOES) && !stack.isBroken();
    }

    public static boolean soil(int block) {
        return tilled(block) || arable(block);
    }

    public static boolean tilled(int block) {
        BlockType type = BlockType.getAssetMap().getAsset(block);
        return type != null && TILLED.equals(type.getId());
    }

    public static boolean arable(int block) {
        BlockType type = BlockType.getAssetMap().getAsset(block);
        return type != null && ARABLE.contains(type.getId());
    }

    public static boolean ripe(int block) {
        BlockType type = BlockType.getAssetMap().getAsset(block);
        return type != null && type.getFarming() != null && type.getGathering() != null
            && type.getGathering().isHarvestable();
    }

    public static boolean growing(int block) {
        BlockType type = BlockType.getAssetMap().getAsset(block);
        return type != null && type.getFarming() != null && !ripe(block);
    }

    public static boolean weed(int block) {
        BlockType type = BlockType.getAssetMap().getAsset(block);
        return type != null && type.getFarming() == null && type.getGathering() != null && type.getGathering().isSoft();
    }

    public static IntSet harvestable(IntSet blocks) {
        IntSet ripe = new IntOpenHashSet();
        blocks.forEach(block -> {
            if (ripe(block)) {
                ripe.add(block);
            }
        });
        return ripe;
    }

    static boolean regrows(BlockType type) {
        return type != null && type.getFarming() != null && type.getFarming().getStageSetAfterHarvest() != null
            && type.getGathering() != null && type.getGathering().isHarvestable();
    }

    static ItemStack till(Self self, SectionReader blocks, Vector3i soil) {
        short slot = Masonry.grip(self, Garden::usable);
        ItemContainer belt =
            self.commands().getComponent(self.ref(), InventoryComponent.Hotbar.getComponentType()).getInventory();
        ItemStack hoe = slot < 0 ? null : belt.getItemStack(slot);
        ChunkStore chunks = self.world().getChunkStore();
        Ref<ChunkStore> section = chunks.getChunkSectionReferenceAtBlock(soil.x, soil.y, soil.z);
        if (hoe == null || section == null || !section.isValid()
            || !arable(blocks.getBlock(soil.x, soil.y, soil.z))) {
            return null;
        }
        int tilled = BlockType.getAssetMap().getIndex(TILLED);
        if (!BlockOperations.setBlock(ChunkGrid.getParentChunkGrid(chunks.getStore(), section), section,
            soil.x, soil.y, soil.z, tilled, BlockType.getAssetMap().getAsset(tilled),
            blocks.getRotationIndex(soil.x, soil.y, soil.z), 0, CHANGE_SETTINGS)) {
            return null;
        }
        belt.setItemStackForSlot(slot, hoe.withIncreasedDurability(-1));
        return hoe;
    }

    static boolean sow(Self self, SectionReader blocks, Vector3i plot) {
        return tilled(blocks.getBlock(plot.x, plot.y - 1, plot.z)) && blocks.getBlock(plot.x, plot.y, plot.z) == 0
            && Masonry.plant(self, blocks, SEED, CROP, plot);
    }

    private static boolean crop(String item) {
        return item.startsWith("Plant_Crop_") && (item.endsWith("_Item") || item.contains("Mushroom"));
    }
}
