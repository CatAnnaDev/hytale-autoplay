package fr.catanna.autoplay.items;

import com.hypixel.hytale.builtin.crafting.component.CraftingManager;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import fr.catanna.autoplay.world.Self;
import java.util.Set;
import java.util.function.Predicate;
import org.joml.Vector3i;

public final class Satchel implements Supplies {
    private static final MaterialQuantity FUEL = new MaterialQuantity(null, "Fuel", null, 1, null);

    private static final Set<String> TOO_USEFUL_TO_BURN = Set.of("Ingredient_Fibre", "Ingredient_Stick");
    private static final String FURNITURE = "Furniture_";
    private static final String BENCH = "Bench_";
    static final double FAR = 300;
    static final double ASTRAY = 60;
    private static final Set<String> TIMBER_LAST = Set.of("Wood_Azure_Trunk");
    private static final double WORN = 0.25;

    private final Self self;
    private final Workstations stations;

    public Satchel(Self self, Workstations stations) {
        this.self = self;
        this.stations = stations;
    }

    @Override
    public int count(MaterialQuantity material) {
        ItemContainer inventory = of(self);
        int total = 0;
        for (short slot = 0; slot < inventory.getCapacity(); slot++) {
            ItemStack stack = inventory.getItemStack(slot);
            if (!ItemStack.isEmpty(stack) && counts(material, stack)) {
                total += stack.getQuantity();
            }
        }
        return total;
    }

    @Override
    public boolean owns(String item) {
        return equipped(self, item) || Pack.worn(self, item);
    }

    static boolean equipped(Self self, String item) {
        return rivaled(of(self), item) || rivaled(armor(self), item);
    }

    private static boolean rivaled(ItemContainer container, String item) {
        for (short slot = 0; slot < container.getCapacity(); slot++) {
            ItemStack stack = container.getItemStack(slot);
            if (!ItemStack.isEmpty(stack) && sound(stack) && Gear.rivals(stack.getItem(), item)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean placed(String station) {
        return stations.locate(self, station) != null;
    }

    @Override
    public boolean serves(Formula formula) {
        return Supplies.super.serves(formula)
            && (formula.tier() > 1 || distance(formula.station()) <= ASTRAY || !carries(formula.station()));
    }

    @Override
    public boolean home() {
        return stations.home(self);
    }

    private boolean carries(String station) {
        ItemContainer inventory = of(self);
        for (short slot = 0; slot < inventory.getCapacity(); slot++) {
            ItemStack stack = inventory.getItemStack(slot);
            BlockType block = ItemStack.isEmpty(stack) || !stack.getItemId().startsWith(BENCH) ? null
                : BlockType.getAssetMap().getAsset(stack.getItemId());
            if (block != null && block.getBench() != null && station.equals(block.getBench().getId())) {
                return true;
            }
        }
        return false;
    }

    double distance(String station) {
        Vector3i place = stations.locate(self, station);
        return place == null ? Double.POSITIVE_INFINITY : self.position().distance(place.x, place.y, place.z);
    }

    @Override
    public int level(String station) {
        return stations.level(self, station);
    }

    @Override
    public boolean remote(String station, int tier) {
        Vector3i place = tier > 1 ? stations.locate(self, station, tier) : null;
        return place != null && self.position().distance(place.x, place.y, place.z) > FAR;
    }

    public static ItemContainer of(Self self) {
        return InventoryComponent.getCombined(self.commands(), self.ref(), InventoryComponent.HOTBAR_STORAGE_BACKPACK);
    }

    static ItemContainer storage(Self self) {
        return InventoryComponent.getCombined(self.commands(), self.ref(),
            InventoryComponent.Storage.getComponentType(), InventoryComponent.Backpack.getComponentType());
    }

    public static int weigh(Self self) {
        ItemContainer inventory = of(self);
        int total = 0;
        for (short slot = 0; slot < inventory.getCapacity(); slot++) {
            ItemStack stack = inventory.getItemStack(slot);
            if (!ItemStack.isEmpty(stack)) {
                total = 31 * total + 7 * stack.getItemId().hashCode() + stack.getQuantity();
            }
        }
        return total;
    }

    public static double condition(ItemStack stack) {
        return stack.getMaxDurability() <= 0 ? 1 : stack.getDurability() / stack.getMaxDurability();
    }

    static boolean sound(ItemStack stack) {
        return !stack.isBroken() && condition(stack) >= WORN;
    }

    public static boolean lacks(Self self, String item) {
        return find(self, item) < 0;
    }

    static short find(Self self, String item) {
        return slotOf(of(self), item);
    }

    public static double burnSeconds(Self self) {
        ItemContainer inventory = of(self);
        double seconds = 0;
        for (short slot = 0; slot < inventory.getCapacity(); slot++) {
            ItemStack stack = inventory.getItemStack(slot);
            if (!ItemStack.isEmpty(stack) && burns(stack)) {
                seconds += stack.getQuantity() * stack.getItem().getFuelQuality();
            }
        }
        return seconds;
    }

    static void stoke(ItemContainer from, ItemContainer to, double seconds) {
        double left = feed(from, to, seconds, stack -> !TIMBER_LAST.contains(stack.getItemId()));
        feed(from, to, left, stack -> true);
    }

    private static double feed(ItemContainer from, ItemContainer to, double seconds, Predicate<ItemStack> wanted) {
        double left = seconds;
        for (short slot = 0; slot < from.getCapacity() && left > 0; slot++) {
            ItemStack stack = from.getItemStack(slot);
            if (ItemStack.isEmpty(stack) || !wanted.test(stack) || !burns(stack) || stack.getItem().getFuelQuality() <= 0) {
                continue;
            }
            double quality = stack.getItem().getFuelQuality();
            left -= transfer(from, to, (int) Math.ceil(left / quality), stack::equals) * quality;
        }
        return left;
    }

    static boolean burns(ItemStack stack) {
        return stack.getItem().getTool() == null && !TOO_USEFUL_TO_BURN.contains(stack.getItemId())
            && !stack.getItemId().startsWith(FURNITURE) && !stack.getItemId().startsWith(BENCH)
            && CraftingManager.matches(FUEL, stack);
    }

    static boolean counts(MaterialQuantity material, ItemStack stack) {
        return FUEL.getResourceTypeId().equals(material.getResourceTypeId())
            ? burns(stack) : CraftingManager.matches(material, stack);
    }

    static int transfer(ItemContainer from, ItemContainer to, int limit, Predicate<ItemStack> wanted) {
        int moved = 0;
        for (short slot = 0; slot < from.getCapacity() && moved < limit; slot++) {
            ItemStack stack = from.getItemStack(slot);
            if (ItemStack.isEmpty(stack) || !wanted.test(stack)) {
                continue;
            }
            int amount = Math.min(limit - moved, stack.getQuantity());
            ItemStack share = stack.withQuantity(amount);
            if (to.canAddItemStack(share)) {
                from.removeItemStackFromSlot(slot, amount);
                to.addItemStack(share);
                moved += amount;
            }
        }
        return moved;
    }

    static void dress(Self self) {
        ItemContainer inventory = of(self);
        ItemContainer armor = armor(self);
        for (short slot = 0; slot < inventory.getCapacity(); slot++) {
            ItemStack stack = inventory.getItemStack(slot);
            if (ItemStack.isEmpty(stack) || stack.getItem().getArmor() == null || stack.isBroken()) {
                continue;
            }
            short place = (short) stack.getItem().getArmor().getArmorSlot().getValue();
            if (sturdiness(armor.getItemStack(place)) < sturdiness(stack)) {
                inventory.moveItemStackFromSlotToSlot(slot, 1, armor, place);
            }
        }
    }

    private static double sturdiness(ItemStack stack) {
        if (ItemStack.isEmpty(stack) || stack.isBroken()) {
            return 0;
        }
        return Gear.protection(stack.getItem());
    }

    static ItemContainer armor(Self self) {
        return self.commands().getComponent(self.ref(), InventoryComponent.Armor.getComponentType()).getInventory();
    }

    static short slotOf(ItemContainer container, String item) {
        for (short slot = 0; slot < container.getCapacity(); slot++) {
            ItemStack stack = container.getItemStack(slot);
            if (!ItemStack.isEmpty(stack) && item.equals(stack.getItemId()) && sound(stack)) {
                return slot;
            }
        }
        return -1;
    }
}
