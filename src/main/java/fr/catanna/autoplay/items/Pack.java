package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayList;
import java.util.List;

public final class Pack {
    public static final String UPGRADE = "Upgrade_Backpack_";
    private static final int ROW = InventoryComponent.DEFAULT_STORAGE_COLUMNS;

    private Pack() {}

    public static int level(String item) {
        return item.startsWith(UPGRADE) ? Integer.parseInt(item.substring(UPGRADE.length())) : 0;
    }

    static boolean opens(String item, int capacity) {
        return level(item) > 0 && capacity == (level(item) - 1) * ROW;
    }

    static boolean covers(int capacity, String item) {
        return level(item) > 0 && capacity >= level(item) * ROW;
    }

    static boolean worn(Self self, String item) {
        return level(item) > 0 && covers(capacity(self), item);
    }

    static boolean fits(Self self, String item) {
        return opens(item, capacity(self));
    }

    static boolean open(Self self) {
        InventoryComponent.Backpack backpack = backpack(self);
        if (backpack == null) {
            return false;
        }
        int capacity = capacity(self);
        ItemContainer bag = Satchel.of(self);
        for (short slot = 0; slot < bag.getCapacity(); slot++) {
            ItemStack stack = bag.getItemStack(slot);
            if (!ItemStack.isEmpty(stack) && opens(stack.getItemId(), capacity)
                && bag.removeItemStackFromSlot(slot, 1).succeeded()) {
                List<ItemStack> overflow = new ArrayList<>();
                backpack.resize((short) (level(stack.getItemId()) * ROW), overflow);
                return true;
            }
        }
        return false;
    }

    private static int capacity(Self self) {
        InventoryComponent.Backpack backpack = backpack(self);
        return backpack == null || backpack.getInventory() == null ? 0 : backpack.getInventory().getCapacity();
    }

    private static InventoryComponent.Backpack backpack(Self self) {
        return self.commands().getComponent(self.ref(), InventoryComponent.Backpack.getComponentType());
    }
}
