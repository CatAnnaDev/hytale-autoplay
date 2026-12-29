package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.asset.type.item.config.ItemTool;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import fr.catanna.autoplay.world.Self;

public final class Endurance {
    public static final int MARGIN = 60;
    private static final String PICKAXE = "Tool_Pickaxe";
    private static final int MOST_PICKAXES = 3;

    private Endurance() {}

    public static int strikes(Self self) {
        ItemContainer inventory = Satchel.of(self);
        int total = 0;
        for (short slot = 0; slot < inventory.getCapacity(); slot++) {
            ItemStack stack = inventory.getItemStack(slot);
            if (digs(stack)) {
                total += strikes(stack.getDurability(), loss(stack.getItem()));
            }
        }
        return total;
    }

    public static boolean laden(Self self) {
        ItemContainer inventory = Satchel.of(self);
        int pickaxes = 0;
        for (short slot = 0; slot < inventory.getCapacity(); slot++) {
            if (digs(inventory.getItemStack(slot))) {
                pickaxes++;
            }
        }
        return pickaxes >= MOST_PICKAXES;
    }

    public static int roundTrip(int digging) {
        return 2 * digging + MARGIN;
    }

    public static int wayBack(int digging) {
        return digging + MARGIN / 2;
    }

    static int strikes(double durability, double loss) {
        return loss <= 0 ? Integer.MAX_VALUE / 64 : (int) (durability / loss);
    }

    static boolean digs(ItemStack stack) {
        return !ItemStack.isEmpty(stack) && !stack.isBroken() && stack.getItemId().startsWith(PICKAXE);
    }

    private static double loss(Item item) {
        ItemTool.DurabilityLossBlockTypes[] losses =
            item.getTool() == null ? null : item.getTool().getDurabilityLossBlockTypes();
        double worst = item.getDurabilityLossOnHit();
        if (losses != null) {
            for (ItemTool.DurabilityLossBlockTypes entry : losses) {
                worst = Math.max(worst, entry.getDurabilityLossOnHit());
            }
        }
        return worst;
    }
}
