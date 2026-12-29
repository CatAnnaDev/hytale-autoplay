package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import fr.catanna.autoplay.world.Self;

public record Muster(int tier, int meals, int arrows, boolean bow, int free, double vigor) {
    public static Muster of(Self self, double vigor) {
        ItemContainer inventory = Satchel.of(self);
        int meals = 0;
        int arrows = 0;
        int free = 0;
        boolean bow = false;
        for (short slot = 0; slot < inventory.getCapacity(); slot++) {
            ItemStack stack = inventory.getItemStack(slot);
            if (ItemStack.isEmpty(stack)) {
                free++;
            } else if (Quiver.ARROW.equals(stack.getItemId())) {
                arrows += stack.getQuantity();
            } else if (stack.getItemId().startsWith(Quiver.BOW)) {
                bow |= Satchel.sound(stack);
            } else if (Rations.heals(stack)) {
                meals += stack.getQuantity();
            }
        }
        return new Muster(Readiness.zone(self), meals, arrows, bow, free, vigor);
    }
}
