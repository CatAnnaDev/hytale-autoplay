package fr.catanna.autoplay.world;

import com.hypixel.hytale.protocol.ApplicationEffects;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.protocol.MovementEffects;
import com.hypixel.hytale.protocol.ValueType;
import com.hypixel.hytale.server.core.asset.type.entityeffect.config.EntityEffect;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public record Trait(String name, Map<String, Float> harm, double mending, boolean share, double period, double pace,
                    boolean rooted, boolean sprintless, boolean jumpless, boolean stunning) {
    private static final Map<Integer, Trait> KNOWN = new ConcurrentHashMap<>();

    static Trait of(int index) {
        return KNOWN.computeIfAbsent(index, key -> read(EntityEffect.getAssetMap().getAsset(key)));
    }

    private static Trait read(EntityEffect effect) {
        ApplicationEffects body = effect.getApplicationEffects() == null ? null : effect.getApplicationEffects().toPacket();
        MovementEffects legs = body == null ? null : body.movementEffects;
        double pace = (body == null ? 1 : body.horizontalSpeedMultiplier)
            * (legs == null || legs.speedMultiplier <= 0 ? 1 : legs.speedMultiplier);
        return new Trait(effect.getId(),
            effect.getDamageCalculator() == null || effect.getDamageCalculator().getBaseDamage() == null
                ? Map.of() : Map.copyOf(effect.getDamageCalculator().getBaseDamage()),
            effect.getEntityStats() == null ? 0 : effect.getEntityStats().get(DefaultEntityStatTypes.getHealth()),
            effect.getValueType() == ValueType.Percent, effect.getDamageCalculatorCooldown(), pace,
            pace <= 0 || legs != null && legs.disableForward && legs.disableBackward,
            legs != null && legs.disableSprint, legs != null && legs.disableJump,
            body != null && body.abilityEffects != null && body.abilityEffects.disabled != null
                && Arrays.asList(body.abilityEffects.disabled).contains(InteractionType.Primary));
    }
}
