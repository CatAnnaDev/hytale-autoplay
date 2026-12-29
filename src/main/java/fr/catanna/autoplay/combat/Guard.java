package fr.catanna.autoplay.combat;

import com.hypixel.hytale.component.ComponentAccessor;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.protocol.AnimationSlot;
import com.hypixel.hytale.server.core.entity.AnimationUtils;
import com.hypixel.hytale.server.core.entity.damage.DamageDataComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import com.hypixel.hytale.server.core.modules.entitystats.asset.EntityStatType;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.client.WieldingInteraction;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.items.Style;
import fr.catanna.autoplay.motion.Breath;
import fr.catanna.autoplay.world.Self;

public final class Guard {
    private static final String POSE = "Guard";
    private static final float RAISING_COST = 0.5f;
    private static final double DAMAGE_PER_BREATH = 7;
    private static final float FOLLOW_UP_SECONDS = 0.35f;
    private static final String REST_DELAY = "StaminaRegenDelay";
    private static final float REST_SECONDS = 0.5f;

    private float calm;
    private boolean raised;
    private boolean struck;
    private double breath;

    boolean cover(float delta, Self self, float noticed, double force, ItemStack held) {
        double left = breath(self);
        if (raised) {
            calm = left < breath ? 0 : calm + delta;
            struck |= left < breath;
            breath = left;
        }
        if (!worthwhile(noticed, left, force, raised) || struck && calm > FOLLOW_UP_SECONDS
            || !Style.of(held).guards()) {
            struck &= noticed > 0;
            lower(self);
            return false;
        }
        if (!raised) {
            raise(self, held);
        }
        return raised;
    }

    static boolean worthwhile(float noticed, double breath, double blow, boolean raised) {
        return noticed >= Reflex.REACTION_SECONDS && breath >= blow / DAMAGE_PER_BREATH + (raised ? 0 : RAISING_COST);
    }

    boolean parried() {
        return raised && struck;
    }

    void lower(Self self) {
        if (raised) {
            raised = false;
            drop(self.commands(), self.ref());
            EntityStatMap stats = stats(self);
            int delay = EntityStatType.getAssetMap().getIndex(REST_DELAY);
            stats.setStatValue(delay, Math.min(stats.get(delay).get(), -REST_SECONDS));
        }
    }

    public static void drop(ComponentAccessor<EntityStore> store, Ref<EntityStore> ref) {
        DamageDataComponent state = store.getComponent(ref, DamageDataComponent.getComponentType());
        if (state != null && state.getCurrentWielding() != null) {
            state.setCurrentWielding(null);
            AnimationUtils.stopAnimation(ref, AnimationSlot.Action, true, store);
        }
    }

    private void raise(Self self, ItemStack held) {
        DamageDataComponent state = self.commands().getComponent(self.ref(), DamageDataComponent.getComponentType());
        if (state == null || !(Interaction.getAssetMap().getAsset(Style.of(held).stance()) instanceof WieldingInteraction stance)) {
            return;
        }
        stats(self).subtractStatValue(DefaultEntityStatTypes.getStamina(), RAISING_COST);
        breath = breath(self);
        state.setCurrentWielding(stance);
        AnimationUtils.playAnimation(self.ref(), AnimationSlot.Action, held.getItem().getPlayerAnimationsId(), POSE,
            true, self.commands());
        raised = true;
        struck = false;
        calm = 0;
    }

    private static double breath(Self self) {
        return Breath.left(stats(self));
    }

    private static EntityStatMap stats(Self self) {
        return self.commands().getComponent(self.ref(), EntityStatMap.getComponentType());
    }
}
