package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.gameplay.WorldConfig;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.modules.interaction.BlockHarvestUtils;
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import fr.catanna.autoplay.world.Self;
import it.unimi.dsi.fastutil.ints.Int2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3i;

public final class Toolkit {
    private static final double STEPS_PER_SECOND = 5.5;
    private static final double CRAFTED_SHARE = 12;
    private static final List<String> NATURAL = List.of("Soil_", "Rock_", "Ore_", "Rubble_", "Plant_", "Wood_");
    private static final List<String> MASONRY = List.of("Brick", "Cobble", "Planks", "_Wall", "_Roof", "Ornate", "_Beam");
    private static final List<String> GROWN = List.of("_Trunk", "_Branch", "_Roots", "_Sticks", "_Leaves");
    private static final List<String> OWNED = List.of("Bench_", "Furniture_", "Container_");

    private static final List<String> PRECIOUS = List.of("Bench_", "_Chest_", "Container_");

    private final List<ItemStack> tools = new ArrayList<>();
    private final Int2DoubleOpenHashMap known = new Int2DoubleOpenHashMap();
    private final WorldConfig rules;
    private final FloatArrayList cadences = new FloatArrayList();

    public Toolkit(Self self) {
        rules = self.world().getGameplayConfig().getWorldConfig();
        tools.add(ItemStack.EMPTY);
        boolean spare = Endurance.strikes(self) > Endurance.MARGIN;
        ItemContainer inventory = Satchel.of(self);
        for (short slot = 0; slot < inventory.getCapacity(); slot++) {
            ItemStack stack = inventory.getItemStack(slot);
            if (!ItemStack.isEmpty(stack) && stack.getItem().getTool() != null && (spare || !Endurance.digs(stack))) {
                tools.add(stack);
            }
        }
        tools.forEach(tool -> cadences.add(Cadence.seconds(self, tool)));
    }

    public double effort(int block) {
        return known.computeIfAbsent(block, this::price);
    }

    public static boolean owned(String block) {
        return OWNED.stream().anyMatch(block::contains);
    }

    public static boolean precious(String block) {
        return PRECIOUS.stream().anyMatch(block::contains);
    }

    public static boolean burdens(int block) {
        BlockType type = block == BlockType.EMPTY_ID ? null : BlockType.getAssetMap().getAsset(block);
        return type != null && precious(type.getId());
    }

    public static boolean bears(SectionReader blocks, Vector3i cell) {
        return burdens(blocks.getBlock(cell.x, cell.y + 1, cell.z)) && !burdens(blocks.getBlock(cell.x, cell.y, cell.z));
    }

    private double price(int id) {
        BlockType block = BlockType.getAssetMap().getAsset(id);
        if (id == BlockType.EMPTY_ID || block == null || owned(block.getId()) || !rules.isBlockBreakingAllowed(block)) {
            return Double.POSITIVE_INFINITY;
        }
        double quickest = Double.POSITIVE_INFINITY;
        for (int index = 0; index < tools.size(); index++) {
            int hits = BlockHarvestUtils.shouldPickupByInteraction(block)
                ? 1 : Tools.hits(Tools.power(tools.get(index), block));
            if (hits <= Tools.MAX_HITS) {
                quickest = Math.min(quickest, hits * cadences.getFloat(index));
            }
        }
        return quickest * STEPS_PER_SECOND * (natural(block.getId()) ? 1 : CRAFTED_SHARE);
    }

    public static boolean natural(String block) {
        return NATURAL.stream().anyMatch(block::startsWith) && MASONRY.stream().noneMatch(block::contains)
            && (!block.startsWith("Wood_") || GROWN.stream().anyMatch(block::contains));
    }
}
