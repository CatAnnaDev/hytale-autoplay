package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import fr.catanna.autoplay.world.Self;

public record Stock(int meals, int strikes, int arrows, int room) {
    public static Stock of(Self self) {
        ItemContainer inventory = Satchel.of(self);
        int meals = 0;
        for (short slot = 0; slot < inventory.getCapacity(); slot++) {
            ItemStack stack = inventory.getItemStack(slot);
            meals += Rations.heals(stack) ? stack.getQuantity() : 0;
        }
        return new Stock(meals, Endurance.strikes(self), Quiver.arrows(self), Cargo.free(self));
    }
}
