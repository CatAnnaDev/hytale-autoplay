package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockGathering;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.asset.type.item.config.ItemToolSpec;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.modules.interaction.BlockHarvestUtils;
import fr.catanna.autoplay.world.Self;
import it.unimi.dsi.fastutil.ints.IntSet;

public final class Tools {
    public static final int QUICK_HITS = 8;
    public static final int MAX_HITS = 40;
    public static final int IMPOSSIBLE = Integer.MAX_VALUE;

    private Tools() {}

    public static int hits(Self self, BlockType block) {
        if (BlockHarvestUtils.shouldPickupByInteraction(block)) {
            return 1;
        }
        ItemContainer hotbar = hotbar(self).getInventory();
        ItemContainer storage = storage(self);
        float power = power(hotbar.getItemStack(best(self, hotbar, block, (short) 0)), block);
        if (storage.getCapacity() > 0) {
            power = Math.max(power, power(storage.getItemStack(best(self, storage, block, (short) 0)), block));
        }
        return hits(power);
    }

    public static float seconds(Self self, BlockType block) {
        ItemContainer inventory = Satchel.of(self);
        float quickest = seconds(self, ItemStack.EMPTY, block);
        for (short slot = 0; slot < inventory.getCapacity(); slot++) {
            quickest = Math.min(quickest, seconds(self, inventory.getItemStack(slot), block));
        }
        return quickest;
    }

    static float seconds(Self self, ItemStack stack, BlockType block) {
        int hits = hits(power(stack, block));
        return hits == IMPOSSIBLE ? Float.POSITIVE_INFINITY : hits * Cadence.seconds(self, stack);
    }

    public static int hits(float power) {
        return power <= 0 ? IMPOSSIBLE : (int) Math.ceil(1 / power - 1e-4);
    }

    public static ItemStack hold(Self self, BlockType block) {
        InventoryComponent.Hotbar hotbar = hotbar(self);
        ItemContainer belt = hotbar.getInventory();
        short active = (short) Math.max(0, hotbar.getActiveSlot());
        short chosen = best(self, belt, block, active);
        ItemContainer storage = storage(self);
        if (storage.getCapacity() > 0) {
            short stored = best(self, storage, block, (short) 0);
            if (seconds(self, storage.getItemStack(stored), block) < seconds(self, belt.getItemStack(chosen), block)) {
                Belt.fetch(storage, stored, belt);
                chosen = best(self, belt, block, active);
            }
        }
        Belt.select(self, hotbar, chosen);
        return belt.getItemStack(chosen);
    }

    private static short best(Self self, ItemContainer container, BlockType block, short preferred) {
        short best = preferred;
        float quickest = seconds(self, container.getItemStack(preferred), block);
        int bulk = bulk(container.getItemStack(preferred));
        for (short slot = 0; slot < container.getCapacity(); slot++) {
            ItemStack stack = container.getItemStack(slot);
            float seconds = seconds(self, stack, block);
            if (seconds < quickest || seconds == quickest && bulk(stack) < bulk) {
                best = slot;
                quickest = seconds;
                bulk = bulk(stack);
            }
        }
        return best;
    }

    private static int bulk(ItemStack stack) {
        return ItemStack.isEmpty(stack) ? 0 : stack.getItem().getTool() == null ? 2 : 1;
    }

    static String weakest(IntSet blocks) {
        for (String pickaxe : Goals.PICKAXES) {
            ItemStack stack = new ItemStack(pickaxe);
            for (int block : blocks) {
                if (power(stack, BlockType.getAssetMap().getAsset(block)) > 0) {
                    return pickaxe.equals(Goals.SPARE_TOOL) ? "" : pickaxe;
                }
            }
        }
        return "";
    }

    static float power(ItemStack stack, BlockType block) {
        BlockGathering gathering = block.getGathering();
        if (gathering == null || !ItemStack.isEmpty(stack) && stack.isBroken()) {
            return 0;
        }
        Item item = ItemStack.isEmpty(stack) ? null : stack.getItem();
        boolean weapon = item != null && item.getWeapon() != null;
        if (gathering.getBreaking() != null && gathering.getBreaking().getGatherType() != null
            && !weapon && (item == null || item.getBuilderTool() == null)) {
            String material = gathering.getBreaking().getGatherType();
            ItemToolSpec spec = item == null || item.getTool() == null
                ? ItemToolSpec.getAssetMap().getAsset(material)
                : specFor(item.getTool().getSpecs(), material);
            if (spec != null && !spec.isIncorrect() && spec.getQuality() >= gathering.getBreaking().getQuality()) {
                return spec.getPower();
            }
        }
        return gathering.isSoft() && (!weapon || gathering.getSoft().isWeaponBreakable()) ? 1 : 0;
    }

    private static ItemToolSpec specFor(ItemToolSpec[] specs, String material) {
        if (specs != null) {
            for (ItemToolSpec spec : specs) {
                if (material.equals(spec.getGatherType())) {
                    return spec;
                }
            }
        }
        return null;
    }

    private static InventoryComponent.Hotbar hotbar(Self self) {
        return self.commands().getComponent(self.ref(), InventoryComponent.Hotbar.getComponentType());
    }

    private static ItemContainer storage(Self self) {
        return Satchel.storage(self);
    }
}
