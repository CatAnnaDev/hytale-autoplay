package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import fr.catanna.autoplay.world.Self;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

public final class Quiver {
    private static final int FEWEST = 3;
    private static final double USUAL_HEALTH = 60;
    private static final double ON_TARGET = 0.8;
    public static final String BOW = "Weapon_Shortbow_";
    public static final String ARROW = "Weapon_Arrow_Crude";

    static final String BENCH = "Workbench";
    private static final MaterialQuantity ARROWS = new MaterialQuantity(ARROW, null, null, 1, null);
    private static final int LOW = 8;
    private static final int FULL = 48;
    private static final double NEAR = 16;
    private static final double ERRAND = 64;

    private static final Map<String, Launcher> KNOWN = new ConcurrentHashMap<>();

    private Quiver() {}

    public static boolean ready(Self self) {
        return find(Satchel.of(self), Quiver::usable) >= 0 && find(Satchel.of(self), Quiver::arrow) >= 0;
    }

    public static int arrows(Self self) {
        return Satchel.of(self).countItemStacks(Quiver::arrow);
    }

    public static double perSecond(Self self) {
        Launcher best = arrows(self) < FEWEST ? null : choose(self, USUAL_HEALTH, Double.POSITIVE_INFINITY);
        return best == null ? 0 : USUAL_HEALTH / best.killing(USUAL_HEALTH) * ON_TARGET;
    }

    public static double volley(Self self) {
        Launcher best = choose(self, USUAL_HEALTH, Double.POSITIVE_INFINITY);
        return best == null ? 0 : best.volley(arrows(self)) * ON_TARGET;
    }

    public static Launcher choose(Self self, double health, double window) {
        ItemContainer inventory = Satchel.of(self);
        Launcher best = null;
        int arrows = inventory.countItemStacks(Quiver::arrow);
        for (short slot = 0; slot < inventory.getCapacity(); slot++) {
            ItemStack stack = inventory.getItemStack(slot);
            if (ItemStack.isEmpty(stack) || !usable(stack)) {
                continue;
            }
            Launcher found = KNOWN.computeIfAbsent(stack.getItemId(), id -> Launcher.of(stack.getItem()));
            if (best == null || found.supplied(health, arrows) && found.beats(best, health, window)
                || !best.supplied(health, arrows) && found.shots(health) < best.shots(health)) {
                best = found;
            }
        }
        return best;
    }

    public static ItemStack draw(Self self, String item) {
        InventoryComponent.Hotbar hotbar =
            self.commands().getComponent(self.ref(), InventoryComponent.Hotbar.getComponentType());
        Predicate<ItemStack> wanted = stack -> stack.getItemId().equals(item) && Satchel.sound(stack);
        short carried = find(hotbar.getInventory(), wanted);
        if (carried < 0) {
            ItemContainer storage = Satchel.storage(self);
            short stored = find(storage, wanted);
            if (stored < 0) {
                return null;
            }
            Belt.fetch(storage, stored, hotbar.getInventory());
            carried = find(hotbar.getInventory(), wanted);
        }
        if (carried < 0) {
            return null;
        }
        if (carried != hotbar.getActiveSlot()) {
            Belt.select(self, hotbar, carried);
        }
        return hotbar.getInventory().getItemStack(carried);
    }

    public static boolean spend(Self self) {
        ItemContainer inventory = Satchel.of(self);
        short slot = find(inventory, Quiver::arrow);
        return slot >= 0 && inventory.removeItemStackFromSlot(slot, 1).succeeded();
    }

    static boolean empty(Supplies supplies) {
        return supplies.owns(BOW + "Crude") && supplies.count(ARROWS) == 0;
    }

    static Plan restock(Planner planner, Supplies supplies, double bench) {
        int left = supplies.count(ARROWS);
        if (!supplies.owns(BOW + "Crude") && !supplies.owns(Launcher.CROSSBOW + "Iron") || !worthwhile(left, bench)) {
            return null;
        }
        Plan plan = planner.make(ARROW, 1);
        return plan == null || left >= LOW && !(plan.step() instanceof Step.Craft) ? null : plan;
    }

    static boolean worthwhile(int left, double bench) {
        return left < LOW && bench <= ERRAND || left < FULL && bench <= NEAR;
    }

    private static boolean usable(ItemStack stack) {
        return Launcher.fits(stack.getItemId()) && Satchel.sound(stack);
    }

    private static boolean arrow(ItemStack stack) {
        return stack.getItemId().equals(ARROW);
    }

    private static int tier(ItemContainer container, short slot) {
        return Goals.tier(container.getItemStack(slot).getItemId());
    }

    private static short find(ItemContainer container, Predicate<ItemStack> wanted) {
        short best = -1;
        for (short slot = 0; slot < container.getCapacity(); slot++) {
            ItemStack stack = container.getItemStack(slot);
            if (!ItemStack.isEmpty(stack) && wanted.test(stack)
                && (best < 0 || tier(container, slot) > tier(container, best))) {
                best = slot;
            }
        }
        return best;
    }
}
