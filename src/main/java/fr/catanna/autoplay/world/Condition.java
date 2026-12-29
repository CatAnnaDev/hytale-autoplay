package fr.catanna.autoplay.world;

import com.hypixel.hytale.server.core.entity.effect.ActiveEntityEffect;
import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

public record Condition(List<Spell> spells) {
    public record Spell(Trait trait, double left) {
        double ticks(double seconds) {
            return trait.period() <= 0 ? 0 : Math.floor(Math.min(seconds, left) / trait.period());
        }
    }

    public static final Condition CLEAR = new Condition(List.of());

    public static Condition of(Self self) {
        EffectControllerComponent effects =
            self.commands().getComponent(self.ref(), EffectControllerComponent.getComponentType());
        if (effects == null || effects.getActiveEffects().isEmpty()) {
            return CLEAR;
        }
        List<Spell> spells = new ArrayList<>(effects.getActiveEffects().size());
        for (ActiveEntityEffect active : effects.getActiveEffects().values()) {
            spells.add(new Spell(Trait.of(active.getEntityEffectIndex()),
                active.isInfinite() ? Double.POSITIVE_INFINITY : active.getRemainingDuration()));
        }
        return new Condition(spells);
    }

    public double tide(double seconds, double ceiling, ToDoubleFunction<String> passed) {
        double tide = 0;
        for (Spell spell : spells) {
            double gain = spell.trait.mending() * (spell.trait.share() ? ceiling / 100 : 1);
            for (Map.Entry<String, Float> harm : spell.trait.harm().entrySet()) {
                gain -= Math.round(harm.getValue() * passed.applyAsDouble(harm.getKey()));
            }
            tide += gain * spell.ticks(seconds);
        }
        return tide;
    }

    public double pace() {
        double pace = 1;
        for (Spell spell : spells) {
            pace *= spell.trait.pace();
        }
        return rooted() ? 0 : pace;
    }

    public boolean rooted() {
        return spells.stream().anyMatch(spell -> spell.trait.rooted());
    }

    public boolean sprintless() {
        return spells.stream().anyMatch(spell -> spell.trait.sprintless());
    }

    public boolean jumpless() {
        return spells.stream().anyMatch(spell -> spell.trait.jumpless());
    }

    public boolean stunned() {
        return spells.stream().anyMatch(spell -> spell.trait.stunning());
    }
}
