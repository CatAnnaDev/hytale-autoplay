package fr.catanna.autoplay.items;

import com.hypixel.hytale.builtin.crafting.component.CraftingManager;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockBreakingDropType;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockGathering;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.core.modules.interaction.BlockHarvestUtils;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class Sources {
    private static final int SAMPLES = 48;

    private final Map<String, IntSet> blocksByItem = new HashMap<>();
    private final Map<String, IntSet> known = new ConcurrentHashMap<>();

    public static Sources scan() {
        Sources sources = new Sources();
        for (BlockType block : BlockType.getAssetMap().getAssetMap().values()) {
            BlockGathering gathering = block.getGathering();
            if (gathering == null) {
                continue;
            }
            int id = BlockType.getAssetMap().getIndex(block.getId());
            if (gathering.isHarvestable()) {
                sources.sample(block, id, 1, gathering.getHarvest().getItemId(), gathering.getHarvest().getDropListId());
            } else if (gathering.isSoft()) {
                sources.sample(block, id, 1, gathering.getSoft().getItemId(), gathering.getSoft().getDropListId());
            } else if (gathering.getBreaking() != null) {
                BlockBreakingDropType breaking = gathering.getBreaking();
                sources.sample(block, id, breaking.getQuantity(), breaking.getItemId(), breaking.getDropListId());
            }
        }
        return sources;
    }

    static String key(MaterialQuantity material) {
        return material.getItemId() + '|' + material.getResourceTypeId() + '|' + material.getTagIndex();
    }

    public IntSet blocksFor(MaterialQuantity material) {
        return known.computeIfAbsent(key(material), key -> IntSets.unmodifiable(search(material)));
    }

    private IntSet search(MaterialQuantity material) {
        IntSet blocks = new IntOpenHashSet();
        blocksByItem.forEach((item, ids) -> {
            if (CraftingManager.matches(material, new ItemStack(item))) {
                blocks.addAll(ids);
            }
        });
        return blocks;
    }

    public IntSet blocksStarting(String prefix) {
        IntSet blocks = new IntOpenHashSet();
        blocksByItem.forEach((item, ids) -> {
            if (item.startsWith(prefix)) {
                blocks.addAll(ids);
            }
        });
        return blocks;
    }

    public int size() {
        return blocksByItem.size();
    }

    private void sample(BlockType block, int id, int quantity, String itemId, String dropListId) {
        int samples = dropListId == null ? 1 : SAMPLES;
        for (int sample = 0; sample < samples; sample++) {
            for (ItemStack drop : BlockHarvestUtils.getDrops(block, quantity, itemId, dropListId)) {
                if (!ItemStack.isEmpty(drop)) {
                    blocksByItem.computeIfAbsent(drop.getItemId(), key -> new IntOpenHashSet()).add(id);
                }
            }
        }
    }
}
