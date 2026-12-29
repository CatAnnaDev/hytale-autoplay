package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import fr.catanna.autoplay.world.Self;
import java.util.List;

public final class Mender {
    static final String KIT = "Tool_Repair_Kit_Iron";
    private static final String BENCH = "Workbench";
    private static final double TIRED = 0.4;
    private static final double LASTING = 0.5;
    private static final int WORTHY_TIER = 2;

    private record Kit(String item, double penalty) {}

    private record Patient(ItemContainer container, short slot, ItemStack stack) {}

    private static final List<Kit> KITS = List.of(new Kit("Tool_Repair_Kit_Goblin", 0), new Kit(KIT, 0.1),
        new Kit("Tool_Repair_Kit_Rare", 0.15), new Kit("Tool_Repair_Kit_Crude", 0.2));

    private Mender() {}

    static double restored(double durability, double ceiling, double original, double penalty) {
        return Math.floor(ceiling - original * penalty * (1 - durability / ceiling));
    }

    static boolean worthwhile(double durability, double ceiling, double original, double penalty) {
        return ceiling > 0 && durability / ceiling < TIRED
            && restored(durability, ceiling, original, penalty) >= original * LASTING;
    }

    public static Plan restock(Planner planner, Supplies supplies, Self self) {
        if (!supplies.placed(BENCH) || kit(self) != null) {
            return null;
        }
        double penalty = KITS.get(1).penalty;
        int worn = worn(Satchel.armor(self), penalty) + worn(Satchel.of(self), penalty);
        return worn == 0 ? null : order(planner, worn);
    }

    static Plan order(Planner planner, int worn) {
        return planner.make(KIT, worn);
    }

    private static int worn(ItemContainer container, double penalty) {
        int worn = 0;
        for (short slot = 0; slot < container.getCapacity(); slot++) {
            worn += suffers(container, slot, penalty) ? 1 : 0;
        }
        return worn;
    }

    static String mend(Self self) {
        Kit kit = kit(self);
        Patient patient = kit == null ? null : patient(self, kit.penalty);
        if (patient == null) {
            return null;
        }
        ItemStack worn = patient.stack;
        ItemContainer bag = Satchel.of(self);
        ItemStack mended = worn.withRestoredDurability(restored(worn.getDurability(), worn.getMaxDurability(),
            worn.getItem().getMaxDurability(), kit.penalty));
        if (!bag.removeItemStackFromSlot(Satchel.find(self, kit.item), 1).succeeded()) {
            return null;
        }
        patient.container.setItemStackForSlot(patient.slot, mended);
        return worn.getItemId();
    }

    private static Kit kit(Self self) {
        for (Kit kit : KITS) {
            if (!Satchel.lacks(self, kit.item)) {
                return kit;
            }
        }
        return null;
    }

    private static Patient patient(Self self, double penalty) {
        Patient dressed = weakest(Satchel.armor(self), penalty);
        return dressed != null ? dressed : weakest(Satchel.of(self), penalty);
    }

    private static Patient weakest(ItemContainer container, double penalty) {
        Patient weakest = null;
        for (short slot = 0; slot < container.getCapacity(); slot++) {
            ItemStack stack = container.getItemStack(slot);
            if (suffers(container, slot, penalty)
                && (weakest == null || Satchel.condition(stack) < Satchel.condition(weakest.stack))) {
                weakest = new Patient(container, slot, stack);
            }
        }
        return weakest;
    }

    private static boolean suffers(ItemContainer container, short slot, double penalty) {
        ItemStack stack = container.getItemStack(slot);
        return !ItemStack.isEmpty(stack) && !stack.isUnbreakable() && stack.getItem().isRepairable()
            && Goals.tier(stack.getItemId()) >= WORTHY_TIER
            && worthwhile(stack.getDurability(), stack.getMaxDurability(), stack.getItem().getMaxDurability(), penalty)
            && !replaced(container, slot);
    }

    private static boolean replaced(ItemContainer container, short slot) {
        String item = container.getItemStack(slot).getItemId();
        for (short other = 0; other < container.getCapacity(); other++) {
            ItemStack rival = container.getItemStack(other);
            if (other != slot && !ItemStack.isEmpty(rival) && Satchel.condition(rival) >= TIRED
                && Gear.rivals(rival.getItem(), item)) {
                return true;
            }
        }
        return false;
    }
}
