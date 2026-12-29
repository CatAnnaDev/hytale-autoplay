package fr.catanna.autoplay.items;

import com.hypixel.hytale.builtin.crafting.component.ProcessingBenchBlock;
import com.hypixel.hytale.component.Component;
import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.modules.block.BlockModule;
import com.hypixel.hytale.server.core.modules.block.components.ItemContainerBlock;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import fr.catanna.autoplay.world.Chronicle;
import fr.catanna.autoplay.world.Hoard;
import fr.catanna.autoplay.world.Self;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.joml.Vector3i;

public final class Chests {
    public static final String ITEM = "Furniture_Crude_Chest_Small";
    private static final double RANGE = 60;
    private static final double CARRY_RANGE = 45;
    private static final double ORE_RANGE = 120;
    public static final double PRECIOUS_RANGE = 250;
    private static final List<String> PRECIOUS = List.of(
        "Ingredient_Bar_", "Ingredient_Leather_", "Ingredient_Fabric_", "Tool_", "Weapon_", "Armor_", "Bench_");
    private static final long SHUN_NANOS = 120_000_000_000L;
    private static final int JUNK_SLOTS = 4;

    private record Contents(Hoard.Store source, List<ItemStack> stacks) {}

    private final Estate estate;
    private final Chronicle records;
    private final Map<Vector3i, Contents> seen = new HashMap<>();
    private final Map<Vector3i, Long> shunned = new HashMap<>();

    public Chests(Chronicle records) {
        estate = new Estate(records);
        this.records = records;
    }

    public Vector3i roomy(Self self) {
        survey(self);
        Vector3i home = nearest(self, records.places(ITEM), PRECIOUS_RANGE,
            place -> records.deed().home(place) && spacious(place));
        return home != null ? home : nearest(self, records.places(ITEM), RANGE, this::spacious);
    }

    public Vector3i refuge(Self self) {
        return nearest(self, records.places(ITEM), Double.POSITIVE_INFINITY, place -> lodge(place) && spacious(place));
    }

    public Vector3i vault(Self self, MaterialQuantity material) {
        return nearest(self, records.hoard().places(), Double.POSITIVE_INFINITY,
            place -> own(place) && count(self, place, material) > 0);
    }

    public boolean lodge(Vector3i place) {
        return !records.deed().inhabited() || records.deed().home(place);
    }

    private boolean spacious(Vector3i place) {
        return records.hoard().at(place) == null || records.hoard().at(place).free() > 0;
    }

    public Vector3i armory(Self self) {
        survey(self);
        return nearest(self, records.hoard().places(), PRECIOUS_RANGE, place -> stacks(place).stream()
            .anyMatch(stack -> Gear.improves(self, stack) && Cargo.fits(self, stack)));
    }

    public Vector3i holding(Self self, MaterialQuantity material) {
        survey(self);
        return nearest(self, records.hoard().places(), PRECIOUS_RANGE, place -> count(self, place, material) > 0);
    }

    static double worthwhile(String item) {
        return PRECIOUS.stream().anyMatch(item::startsWith) ? PRECIOUS_RANGE
            : item.startsWith(Goals.MINED) ? ORE_RANGE : CARRY_RANGE;
    }

    public int count(Self self, MaterialQuantity material) {
        return count(self, material, Double.POSITIVE_INFINITY);
    }

    public int nearby(Self self, MaterialQuantity material) {
        return count(self, material, PRECIOUS_RANGE);
    }

    private int count(Self self, MaterialQuantity material, double range) {
        survey(self);
        int total = 0;
        for (Vector3i place : records.hoard().places()) {
            total += usable(self, place, range) ? count(self, place, material) : 0;
        }
        return total;
    }

    public boolean open(Self self, Vector3i place) {
        ItemContainer chest = container(self, place);
        if (chest == null) {
            records.prune(ITEM, place::equals);
            records.hoard().forget(place);
            return false;
        }
        ProcessingBenchBlock oven = component(self, place, ProcessingBenchBlock.getComponentType());
        records.hoard().note(place, oven != null ? Inventory.of(oven)
            : Inventory.of(own(place) ? Hoard.Kind.CHEST : Hoard.Kind.CACHE, chest));
        return true;
    }

    public boolean own(Vector3i place) {
        return records.knows(ITEM, place);
    }

    private List<ItemStack> stacks(Vector3i place) {
        Hoard.Store store = records.hoard().at(place);
        if (store == null) {
            return List.of();
        }
        Contents contents = seen.get(place);
        if (contents == null || contents.source != store) {
            contents = new Contents(store, Inventory.ready(store));
            seen.put(place, contents);
        }
        return contents.stacks;
    }

    public void shun(Vector3i place) {
        shunned.put(place, System.nanoTime());
    }

    public Thrift.Depot depot(Vector3i place) {
        Hoard.Store store = records.hoard().at(place);
        return store == null || store.free() == 0 ? Thrift.Depot.NONE
            : store.goods().size() < JUNK_SLOTS ? Thrift.Depot.EVERYTHING : Thrift.Depot.GOODS_ONLY;
    }

    public boolean deposit(Self self, Vector3i place, Thrift.Holding holding) {
        ItemContainer chest = container(self, place);
        ItemContainer inventory = Satchel.of(self);
        ItemStack stack = inventory.getItemStack(holding.slot());
        if (chest == null || ItemStack.isEmpty(stack) || !stack.getItemId().equals(holding.item())
            || !chest.canAddItemStack(stack)) {
            return false;
        }
        inventory.moveItemStackFromSlot(holding.slot(), chest);
        save(self, place);
        return true;
    }

    public String equip(Self self, Vector3i place) {
        ItemContainer chest = container(self, place);
        for (short slot = 0; chest != null && slot < chest.getCapacity(); slot++) {
            ItemStack stack = chest.getItemStack(slot);
            if (Gear.improves(self, stack) && Cargo.fits(self, stack)) {
                chest.moveItemStackFromSlot(slot, Satchel.of(self));
                save(self, place);
                return stack.getItemId();
            }
        }
        return null;
    }

    public int withdraw(Self self, Vector3i place, MaterialQuantity material, int amount) {
        ItemContainer chest = container(self, place);
        if (chest == null) {
            return 0;
        }
        int stack = 0;
        for (short slot = 0; slot < chest.getCapacity() && stack == 0; slot++) {
            ItemStack content = chest.getItemStack(slot);
            stack = !ItemStack.isEmpty(content) && Satchel.counts(material, content) ? content.getQuantity() : 0;
        }
        int moved = Satchel.transfer(chest, Satchel.of(self), Math.min(stack, amount),
            content -> Satchel.counts(material, content));
        save(self, place);
        return moved;
    }

    private void survey(Self self) {
        estate.survey(self, place -> open(self, place));
    }

    private Vector3i nearest(Self self, Collection<Vector3i> places, double range, Predicate<Vector3i> suitable) {
        Vector3i best = null;
        double closest = Double.POSITIVE_INFINITY;
        for (Vector3i place : places) {
            double distance = self.position().distanceSquared(place.x, place.y, place.z);
            if (distance < closest && usable(self, place, range) && suitable.test(place)) {
                best = place;
                closest = distance;
            }
        }
        return best;
    }

    private boolean usable(Self self, Vector3i place, double range) {
        Long since = shunned.get(place);
        return self.position().distance(place.x, place.y, place.z) <= range
            && (since == null || System.nanoTime() - since > SHUN_NANOS);
    }

    static ItemContainer container(Self self, Vector3i place) {
        ItemContainerBlock chest = component(self, place, ItemContainerBlock.getComponentType());
        if (chest != null) {
            return chest.getItemContainer();
        }
        ProcessingBenchBlock oven = component(self, place, ProcessingBenchBlock.getComponentType());
        return oven == null ? null : oven.getOutputContainer();
    }

    private static <T extends Component<ChunkStore>> T component(Self self, Vector3i place,
                                                                 ComponentType<ChunkStore, T> type) {
        return BlockModule.getComponent(type, self.world(), place.x, place.y, place.z);
    }

    public void save(Self self, Vector3i place) {
        open(self, place);
        BlockModule.BlockStateInfo info = BlockModule.getComponent(
            BlockModule.BlockStateInfo.getComponentType(), self.world(), place.x, place.y, place.z);
        if (info != null) {
            info.markNeedsSaving();
        }
    }

    private int count(Self self, Vector3i place, MaterialQuantity material) {
        double distance = self.position().distance(place.x, place.y, place.z);
        boolean vault = distance > CARRY_RANGE && own(place);
        if (distance > PRECIOUS_RANGE && !vault) {
            return 0;
        }
        int total = 0;
        for (ItemStack stack : stacks(place)) {
            total += (distance <= worthwhile(stack.getItemId()) || vault && Homeland.treasured(stack.getItemId()))
                && Satchel.counts(material, stack) ? stack.getQuantity() : 0;
        }
        return total;
    }
}
