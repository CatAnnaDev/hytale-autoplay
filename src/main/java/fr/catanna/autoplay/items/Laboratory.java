package fr.catanna.autoplay.items;

import com.hypixel.hytale.builtin.augmentblocks.AugmentBlock;
import com.hypixel.hytale.builtin.augmentblocks.config.AugmentBlockUpgradeLevel;
import com.hypixel.hytale.builtin.augmentblocks.progression.AugmentProgression;
import com.hypixel.hytale.builtin.augmentblocks.ui.AugmentUpgradePage;
import com.hypixel.hytale.protocol.BenchRequirement;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import fr.catanna.autoplay.world.Self;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.List;

public final class Laboratory {
    static final String STATION = "GoblinLab_Workbench";
    private static final String VARIANT = "*";

    private final IntSet benches;
    private final Tinkering tinkering;

    private Laboratory(List<Tinkering.Device> devices, IntSet benches, Lore lore) {
        this.benches = benches;
        tinkering = new Tinkering(devices, item -> design(lore.formula(item)), Laboratory::repaired);
    }

    static Laboratory scan(Lore lore) {
        List<Tinkering.Device> devices = new ArrayList<>();
        IntSet benches = new IntOpenHashSet();
        for (BlockType block : BlockType.getAssetMap().getAssetMap().values()) {
            if (block.getBench() != null && STATION.equals(block.getBench().getId())) {
                benches.add(BlockType.getAssetMap().getIndex(block.getId()));
            }
            Tinkering.Device device = block.getId().startsWith(VARIANT) ? null : device(block);
            if (device != null) {
                devices.add(device);
            }
        }
        return new Laboratory(devices, benches, lore);
    }

    Tinkering tinkering() {
        return tinkering;
    }

    public IntSet blocks(Tinkering.Task task) {
        return switch (task) {
            case Tinkering.Task.Repair repair ->
                IntSet.of(BlockType.getAssetMap().getIndex(repair.device().block()));
            case Tinkering.Task.Make make -> benches;
        };
    }

    public static boolean repaired(Tinkering.Device device) {
        return AugmentProgression.getLevel(device.key()) > 0;
    }

    public static boolean pay(Self self) {
        Player player = self.commands().getComponent(self.ref(), Player.getComponentType());
        if (!(player.getPageManager().getCustomPage() instanceof AugmentUpgradePage page)) {
            return false;
        }
        AugmentUpgradePage.PageData click = new AugmentUpgradePage.PageData();
        click.action = AugmentUpgradePage.Action.Upgrade;
        self.commands().run(store -> page.handleDataEvent(self.ref(), store, click));
        return true;
    }

    public static void unpack(Self self, Tinkering.Device device) {
        InventoryComponent.Backpack backpack =
            self.commands().getComponent(self.ref(), InventoryComponent.Backpack.getComponentType());
        ItemContainer deep = backpack == null ? null : backpack.getInventory();
        if (deep == null) {
            return;
        }
        ItemContainer front =
            InventoryComponent.getCombined(self.commands(), self.ref(), InventoryComponent.HOTBAR_FIRST);
        for (short slot = 0; slot < deep.getCapacity(); slot++) {
            ItemStack stack = deep.getItemStack(slot);
            if (ItemStack.isEmpty(stack) || !costs(device, stack)) {
                continue;
            }
            if (front.canAddItemStack(stack)) {
                deep.moveItemStackFromSlot(slot, front);
                continue;
            }
            short spare = spare(front, device);
            if (spare >= 0) {
                deep.moveItemStackFromSlotToSlot(slot, stack.getQuantity(), front, spare);
            }
        }
    }

    private static short spare(ItemContainer front, Tinkering.Device device) {
        for (short slot = (short) (front.getCapacity() - 1); slot >= 0; slot--) {
            if (!costs(device, front.getItemStack(slot))) {
                return slot;
            }
        }
        return -1;
    }

    private static boolean costs(Tinkering.Device device, ItemStack stack) {
        for (MaterialQuantity cost : device.cost()) {
            if (stack.getItemId().equals(cost.getItemId())) {
                return true;
            }
        }
        return false;
    }

    private static Tinkering.Device device(BlockType block) {
        AugmentBlock augment = block.getBlockEntity() == null
            ? null : block.getBlockEntity().getComponent(AugmentBlock.getComponentType());
        AugmentBlockUpgradeLevel first = augment == null ? null : augment.getLevel(1);
        return first == null || first.getGrantsAugmentTags().length == 0 || augment.getProgressionKey() == null ? null
            : new Tinkering.Device(block.getId(), augment.getProgressionKey(),
                List.of(first.getRequiredAugmentTags()), List.of(first.getGrantsAugmentTags()),
                List.of(first.getCost()));
    }

    private static Tinkering.Design design(Formula formula) {
        if (formula == null || !STATION.equals(formula.station()) || formula.recipe() == null) {
            return null;
        }
        for (BenchRequirement bench : formula.recipe().getBenchRequirement()) {
            if (STATION.equals(bench.id)) {
                return new Tinkering.Design(formula,
                    bench.requiredAugmentTags == null ? List.of() : List.of(bench.requiredAugmentTags));
            }
        }
        return null;
    }
}
