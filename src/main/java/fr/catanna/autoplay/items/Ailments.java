package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.asset.type.entityeffect.config.EntityEffect;
import com.hypixel.hytale.server.core.entity.effect.ActiveEntityEffect;
import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent;
import fr.catanna.autoplay.world.Self;
import java.util.Map;

public record Ailments(double venom, double blaze, double burning, int mending, boolean energized) {
    static final Ailments NONE = new Ailments(0, 0, 0, 0, false);

    record Bout(double damage, double period) {
        double harm(double seconds) {
            return damage * Math.floor(seconds / period);
        }
    }

    static final Map<String, Bout> VENOMS = Map.of(
        "Poison_T1", new Bout(6, 5), "Poison_T2", new Bout(12, 5), "Poison_T3", new Bout(12, 5),
        "Ability_Poison_Stack_A", new Bout(4, 2), "Ability_Poison_Stack_B", new Bout(4, 2),
        "Ability_Poison_Stack_C", new Bout(4, 2));
    static final Map<String, Bout> FLAMES = Map.of(
        "Burn", new Bout(5, 1), "Lava_Burn", new Bout(10, 1), "Flame_Staff_Burn", new Bout(1, 2));
    static final Map<String, Integer> MENDING = Map.of(
        "Potion_Health_Regen_Lesser", 1, "Potion_Health_Regen_Small", 2, "Potion_Health_Regen", 3,
        "Potion_Health_Regen_Greater", 4, "Potion_Health_Regen_Large", 5);
    private static final String ENERGIZING = "Potion_Signature_Regen";

    public static Ailments of(Self self) {
        EffectControllerComponent effects =
            self.commands().getComponent(self.ref(), EffectControllerComponent.getComponentType());
        if (effects == null || effects.getActiveEffects().isEmpty()) {
            return NONE;
        }
        Ailments ailments = NONE;
        for (ActiveEntityEffect active : effects.getActiveEffects().values()) {
            EntityEffect effect = EntityEffect.getAssetMap().getAsset(active.getEntityEffectIndex());
            if (effect != null) {
                ailments = ailments.with(effect.getId(), active.getRemainingDuration());
            }
        }
        return ailments;
    }

    Ailments with(String effect, double seconds) {
        Bout poison = VENOMS.get(effect);
        if (poison != null) {
            return new Ailments(venom + poison.harm(seconds), blaze, burning, mending, energized);
        }
        Bout flame = FLAMES.get(effect);
        if (flame != null) {
            return new Ailments(venom, blaze + flame.damage / flame.period, Math.max(burning, seconds),
                mending, energized);
        }
        Integer rank = MENDING.get(effect);
        return rank == null && !effect.startsWith(ENERGIZING) ? this : new Ailments(venom, blaze, burning,
            Math.max(mending, rank == null ? 0 : rank), energized || rank == null);
    }

    public double spared(double distance, double speed) {
        return blaze * Math.max(0, burning - distance / speed);
    }
}
