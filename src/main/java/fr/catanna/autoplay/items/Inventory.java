package fr.catanna.autoplay.items;

import com.hypixel.hytale.builtin.crafting.component.ProcessingBenchBlock;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import fr.catanna.autoplay.world.Hoard;
import java.util.ArrayList;
import java.util.List;

final class Inventory {
    private Inventory() {}

    static Hoard.Store of(Hoard.Kind kind, ItemContainer container) {
        List<Hoard.Good> goods = new ArrayList<>();
        int taken = list(container, true, goods);
        return new Hoard.Store(kind, goods, container.getCapacity() - taken);
    }

    static Hoard.Store of(ProcessingBenchBlock oven) {
        List<Hoard.Good> goods = new ArrayList<>();
        list(oven.getOutputContainer(), true, goods);
        list(oven.getInputContainer(), false, goods);
        list(oven.getFuelContainer(), false, goods);
        return new Hoard.Store(Hoard.Kind.OVEN, goods, 0);
    }

    static List<ItemStack> ready(Hoard.Store store) {
        return store.goods().stream()
            .filter(good -> good.ready() && Item.getAssetMap().getAsset(good.item()) != null)
            .map(good -> new ItemStack(good.item(), good.quantity(), good.durability(), good.soundness(), null)).toList();
    }

    private static int list(ItemContainer container, boolean ready, List<Hoard.Good> goods) {
        int taken = 0;
        for (short slot = 0; container != null && slot < container.getCapacity(); slot++) {
            ItemStack stack = container.getItemStack(slot);
            if (!ItemStack.isEmpty(stack)) {
                taken++;
                goods.add(new Hoard.Good(stack.getItemId(), stack.getQuantity(), stack.getDurability(),
                    stack.getMaxDurability(), ready));
            }
        }
        return taken;
    }
}
