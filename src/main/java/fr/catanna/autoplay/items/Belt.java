package fr.catanna.autoplay.items;

import com.hypixel.hytale.protocol.packets.inventory.SetActiveSlot;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.InventoryUtils;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import fr.catanna.autoplay.world.Self;

public final class Belt {
    private static final double WORN = 0.25;
    private static final int BEST_WEAPON = 5;

    private Belt() {}

    public static short strongest(ItemContainer belt, short preferred) {
        short best = preferred;
        double most = Blades.rank(belt.getItemStack(preferred));
        for (short slot = 0; slot < belt.getCapacity(); slot++) {
            double strength = Blades.rank(belt.getItemStack(slot));
            if (strength > most) {
                most = strength;
                best = slot;
            }
        }
        return best;
    }

    static void arm(Self self) {
        ItemContainer belt = self.commands().getComponent(
            self.ref(), InventoryComponent.Hotbar.getComponentType()).getInventory();
        ItemContainer storage = Satchel.storage(self);
        double strongest = Blades.rank(belt.getItemStack(strongest(belt, (short) 0)));
        short chosen = -1;
        for (short slot = 0; slot < storage.getCapacity(); slot++) {
            double strength = Blades.rank(storage.getItemStack(slot));
            if (strength > strongest) {
                strongest = strength;
                chosen = slot;
            }
        }
        if (chosen >= 0) {
            fetch(storage, chosen, belt);
        }
    }

    static void fetch(ItemContainer storage, short from, ItemContainer belt) {
        short to = spare(belt);
        ItemStack wanted = storage.getItemStack(from);
        ItemStack swapped = belt.getItemStack(to);
        storage.setItemStackForSlot(from, swapped == null ? ItemStack.EMPTY : swapped);
        belt.setItemStackForSlot(to, wanted);
    }

    private static short spare(ItemContainer belt) {
        short weapon = strongest(belt, (short) 0);
        short spare = 0;
        int cheapest = Integer.MAX_VALUE;
        for (short slot = 0; slot < belt.getCapacity(); slot++) {
            int worth = slot == weapon ? BEST_WEAPON : worth(belt, slot);
            if (worth < cheapest) {
                cheapest = worth;
                spare = slot;
            }
        }
        return spare;
    }

    private static int worth(ItemContainer belt, short slot) {
        ItemStack stack = belt.getItemStack(slot);
        if (ItemStack.isEmpty(stack)) {
            return 0;
        }
        if (stack.getItem().getTool() == null && stack.getItem().getWeapon() == null) {
            return 1;
        }
        return Satchel.condition(stack) < WORN ? 2 : outclassed(belt, slot) ? 3 : 4;
    }

    private static boolean outclassed(ItemContainer belt, short slot) {
        String item = belt.getItemStack(slot).getItemId();
        for (short other = 0; other < belt.getCapacity(); other++) {
            ItemStack rival = belt.getItemStack(other);
            if (other != slot && !ItemStack.isEmpty(rival) && Satchel.condition(rival) >= WORN
                && Gear.rivals(rival.getItem(), item)) {
                return true;
            }
        }
        return false;
    }

    public static void select(Self self, InventoryComponent.Hotbar hotbar, short slot) {
        if (slot != hotbar.getActiveSlot()) {
            InventoryUtils.setActiveSlot(self.ref(), hotbar.getSectionId(), (byte) slot, self.commands());
        }
        self.player().getPacketHandler().writeNoCache(new SetActiveSlot(hotbar.getSectionId(), slot));
    }
}
