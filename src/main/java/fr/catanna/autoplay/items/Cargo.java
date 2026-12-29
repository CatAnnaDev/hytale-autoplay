package fr.catanna.autoplay.items;

import com.hypixel.hytale.builtin.crafting.component.CraftingManager;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.entity.ItemUtils;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.modules.entity.gamemode.GameModeTypes;
import com.hypixel.hytale.server.core.modules.entity.item.ItemComponent;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import org.joml.Vector3i;

public final class Cargo {
    private static final float THROW_SPEED = 6;
    private static final float FORGOTTEN_SECONDS = 60;
    private static final int BRICKS = 40;
    private static final int FUEL = 32;
    private static final String TORCH = "Torch";
    private static final String RESERVED = "Tool_Pickaxe_";
    private static final int TORCHES = 24;
    private static final String BENCH = "Bench_";
    private static final Set<String> PORTABLE = Set.of("Bench_WorkBench", "Bench_Furnace", "Bench_Campfire");
    private static final List<String> JUNK = List.of("Soil_", "Rock_", "Rubble_");
    private static final List<String> SUPPLIES = List.of("Ore_", "Ingredient_Bar_", "Food_", "Plant_Fruit_");
    private static final List<String> GEAR = List.of("Tool_", "Weapon_", "Armor_", "Bench_", "Glider_", "Portal",
        Pads.ITEM);

    private Cargo() {}

    public static int free(Self self) {
        ItemContainer inventory = Satchel.of(self);
        int free = 0;
        for (short slot = 0; slot < inventory.getCapacity(); slot++) {
            free += ItemStack.isEmpty(inventory.getItemStack(slot)) ? 1 : 0;
        }
        return free;
    }

    public static boolean fits(Self self, ItemStack stack) {
        return !ItemStack.isEmpty(stack) && Satchel.of(self).canAddItemStack(stack);
    }

    public static boolean unload(Self self, Vector3i place) {
        ItemContainer chest = Chests.container(self, place);
        if (chest != null) {
            Satchel.transfer(chest, Satchel.of(self), Integer.MAX_VALUE, stack -> true);
        }
        return chest == null || chest.isEmpty();
    }

    public static boolean valuable(ItemStack stack) {
        return !ItemStack.isEmpty(stack) && worth(stack) != Thrift.Worth.JUNK;
    }

    public static List<Thrift.Holding> holdings(Self self, Predicate<String> prized) {
        ItemContainer inventory = Satchel.of(self);
        List<Thrift.Holding> holdings = new ArrayList<>(inventory.getCapacity());
        Set<String> portable = new HashSet<>(PORTABLE);
        for (short slot = 0; slot < inventory.getCapacity(); slot++) {
            ItemStack stack = inventory.getItemStack(slot);
            if (!ItemStack.isEmpty(stack)) {
                Thrift.Worth worth = outclassed(self, inventory, slot) ? Thrift.Worth.OUTCLASSED
                    : stack.getItemId().startsWith(BENCH) && !portable.remove(stack.getItemId()) ? Thrift.Worth.GOODS
                    : worth(stack);
                holdings.add(new Thrift.Holding(slot, stack.getItemId(), stack.getQuantity(),
                    worth == Thrift.Worth.GOODS && prized.test(stack.getItemId()) ? Thrift.Worth.TREASURE : worth));
            }
        }
        return holdings;
    }

    public static List<Thrift.Want> wants(Lore lore, List<String> items) {
        List<Thrift.Want> wants = new ArrayList<>(Wishes.of(lore, items,
            (material, item) -> CraftingManager.matches(material, new ItemStack(item))));
        wants.add(new Thrift.Want(item -> item.contains(TORCH), TORCHES));
        wants.addAll(Apothecary.reserve());
        wants.add(new Thrift.Want(Masonry::builds, BRICKS));
        wants.add(new Thrift.Want(item -> Satchel.burns(new ItemStack(item)), FUEL));
        return wants;
    }

    public static List<Thrift.Want> later(Lore lore, Supplies supplies, List<String> open, List<String> distant) {
        List<Thrift.Want> wants = new ArrayList<>(Wishes.of(lore, distant,
            (material, item) -> CraftingManager.matches(material, new ItemStack(item))));
        Climb.costs(lore, supplies, open).forEach(cost -> wants.add(new Thrift.Want(
            item -> CraftingManager.matches(cost, new ItemStack(item)), cost.getQuantity())));
        wants.replaceAll(Thrift.Want::postponed);
        return wants;
    }

    public static boolean discard(Self self, Thrift.Holding holding) {
        ItemContainer inventory = Satchel.of(self);
        ItemStack stack = inventory.getItemStack(holding.slot());
        if (ItemStack.isEmpty(stack) || !stack.getItemId().equals(holding.item())
            || GameModeTypes.preventsItemDrops(self.ref(), self.commands())) {
            return false;
        }
        ItemStack removed = inventory.removeItemStackFromSlot(holding.slot(), stack.getQuantity()).getOutput();
        Ref<EntityStore> thrown = ItemStack.isEmpty(removed)
            ? null : ItemUtils.throwItem(self.ref(), removed, THROW_SPEED, self.commands());
        if (thrown == null) {
            return false;
        }
        self.commands().run(store -> {
            ItemComponent item = thrown.isValid() ? store.getComponent(thrown, ItemComponent.getComponentType()) : null;
            if (item != null) {
                item.setPickupDelay(FORGOTTEN_SECONDS);
            }
        });
        return true;
    }

    private static boolean outclassed(Self self, ItemContainer inventory, short slot) {
        ItemStack stack = inventory.getItemStack(slot);
        if (stack.getMaxDurability() <= 0 || stack.getItemId().startsWith(RESERVED)) {
            return false;
        }
        return stack.getItem().getArmor() != null && beaten(Satchel.armor(self), (short) -1, stack)
            || beaten(inventory, slot, stack);
    }

    private static boolean beaten(ItemContainer container, short slot, ItemStack stack) {
        for (short other = 0; other < container.getCapacity(); other++) {
            ItemStack rival = container.getItemStack(other);
            if (other != slot && !ItemStack.isEmpty(rival) && Satchel.sound(rival)
                && Gear.rivals(rival.getItem(), stack.getItemId())
                && (other < slot || slot < 0 || !Gear.rivals(stack.getItem(), rival.getItemId()))) {
                return true;
            }
        }
        return false;
    }

    private static Thrift.Worth worth(ItemStack stack) {
        Item item = stack.getItem();
        String id = stack.getItemId();
        if (item.getTool() != null || item.getWeapon() != null || item.getArmor() != null || starts(id, GEAR)) {
            return stack.isBroken() ? Thrift.Worth.WORN : Thrift.Worth.GEAR;
        }
        if (item.isConsumable() || starts(id, SUPPLIES)) {
            return Thrift.Worth.SUPPLY;
        }
        return starts(id, JUNK) ? Thrift.Worth.JUNK : Thrift.Worth.GOODS;
    }

    private static boolean starts(String id, List<String> prefixes) {
        for (String prefix : prefixes) {
            if (id.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
