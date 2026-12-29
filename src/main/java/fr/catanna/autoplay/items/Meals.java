package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatValue;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import fr.catanna.autoplay.motion.Body;
import fr.catanna.autoplay.world.Self;
import java.util.function.ToIntFunction;

final class Meals {
    private static final float BITE_SECONDS = 2.5f;
    private static final long LAPSE_NANOS = 500_000_000L;

    private final Body body;
    private float chewed;
    private String meal;
    private long bitAt = System.nanoTime();

    Meals(Body body) {
        this.body = body;
    }

    boolean eat(float delta, Self self) {
        EffectControllerComponent effects = effects(self);
        double vigor = vigor(self);
        Dish active = Nutrition.active(effects);
        return consume(delta, self, effects, stack -> Nutrition.dish(stack).relief(active, vigor));
    }

    boolean feast(float delta, Self self, int reserve) {
        if (!chewing() && portions(Satchel.of(self)) <= reserve) {
            return false;
        }
        EffectControllerComponent effects = effects(self);
        Dish active = Nutrition.active(effects);
        return consume(delta, self, effects, stack -> Nutrition.dish(stack).zest(active));
    }

    private boolean consume(float delta, Self self, EffectControllerComponent effects, ToIntFunction<ItemStack> taste) {
        InventoryComponent.Hotbar hotbar =
            self.commands().getComponent(self.ref(), InventoryComponent.Hotbar.getComponentType());
        ItemContainer belt = hotbar.getInventory();
        short slot = serve(self, belt, stack -> Nutrition.edible(stack, effects) ? taste.applyAsInt(stack) : Dish.INEDIBLE);
        if (slot < 0) {
            meal = null;
            return false;
        }
        bitAt = System.nanoTime();
        Belt.select(self, hotbar, slot);
        ItemStack food = belt.getItemStack(slot);
        body.rest(self);
        if (!food.getItemId().equals(meal)) {
            meal = food.getItemId();
            chewed = 0;
            body.chew(self, food);
        }
        chewed += delta;
        if (chewed >= BITE_SECONDS) {
            meal = null;
            belt.removeItemStackFromSlot(slot, 1);
            Nutrition.digest(self, food, effects);
        }
        return true;
    }

    private boolean chewing() {
        return meal != null && System.nanoTime() - bitAt < LAPSE_NANOS;
    }

    private short serve(Self self, ItemContainer belt, ToIntFunction<ItemStack> appeal) {
        short held = chewing() ? Satchel.slotOf(belt, meal) : -1;
        if (held >= 0) {
            return held;
        }
        meal = null;
        short slot = best(belt, appeal);
        ItemContainer storage = Satchel.storage(self);
        short stored = best(storage, appeal);
        if (stored < 0 || slot >= 0
            && appeal.applyAsInt(belt.getItemStack(slot)) >= appeal.applyAsInt(storage.getItemStack(stored))) {
            return slot;
        }
        Belt.fetch(storage, stored, belt);
        return best(belt, appeal);
    }

    private static short best(ItemContainer container, ToIntFunction<ItemStack> appeal) {
        short best = -1;
        int strongest = Dish.INEDIBLE;
        for (short slot = 0; slot < container.getCapacity(); slot++) {
            int found = appeal.applyAsInt(container.getItemStack(slot));
            if (found > strongest) {
                strongest = found;
                best = slot;
            }
        }
        return best;
    }

    private static int portions(ItemContainer container) {
        int portions = 0;
        for (short slot = 0; slot < container.getCapacity(); slot++) {
            ItemStack stack = container.getItemStack(slot);
            portions += !ItemStack.isEmpty(stack) && stack.getItem().isConsumable()
                && Nutrition.dish(stack).regeneration() > 0 ? stack.getQuantity() : 0;
        }
        return portions;
    }

    private static EffectControllerComponent effects(Self self) {
        return self.commands().getComponent(self.ref(), EffectControllerComponent.getComponentType());
    }

    private static double vigor(Self self) {
        EntityStatMap stats = self.commands().getComponent(self.ref(), EntityStatMap.getComponentType());
        EntityStatValue health = stats == null ? null : stats.get(DefaultEntityStatTypes.getHealth());
        return health == null ? 0 : health.get() / Math.max(1, health.getMax());
    }
}
