package fr.catanna.autoplay.combat;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent;
import com.hypixel.hytale.server.core.asset.type.entityeffect.config.EntityEffect;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.client.ChainingInteraction;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.role.support.CombatSupport;
import fr.catanna.autoplay.world.Self;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3dc;

final class Reflex {
    static final float REACTION_SECONDS = 0.25f;
    private static final double EARLY = 0.15;
    static final double LATE = 0.12;
    private static final double AFTERMATH = 0.3;
    private static final double RAISING_LEAD = 0.4;
    private static final double RESTARTED = 0.2;
    private static final String ELIGIBLE = "Hit_Interrupt_Eligible";
    private static final List<String> STUBBORN =
        List.of("Hit_Interrupt_Flinch", "Hit_Interrupt_Enraged", "Hit_Interrupt_Recovery_Pending");

    private final Map<Ref<EntityStore>, Float> noticed = new HashMap<>();
    private final Map<Ref<EntityStore>, Integer> swings = new HashMap<>();
    private final Map<Ref<EntityStore>, Leap> leaps = new HashMap<>();

    void watch(float delta, Self self, List<Foe> foes) {
        noticed.keySet().removeIf(ref -> !ref.isValid());
        swings.keySet().removeIf(ref -> !ref.isValid());
        leaps.keySet().removeIf(ref -> !ref.isValid());
        for (Foe foe : foes) {
            CombatSupport attack = foe.ref().isValid() ? CombatSupport.get(foe.ref(), self.commands()) : null;
            if (attack != null && attack.isExecutingAttack()) {
                noticed.merge(foe.ref(), delta, Float::sum);
                if (foe.bite().swings().size() > 1) {
                    follow(self, foe.ref());
                }
                track(delta, self, foe);
            } else {
                noticed.remove(foe.ref());
                leaps.remove(foe.ref());
            }
        }
    }

    float seen(Foe foe) {
        float seen = noticed.getOrDefault(foe.ref(), 0f);
        Leap leap = leaps.get(foe.ref());
        Bite bite = bite(foe);
        return leap == null || seen < bite.leap() ? seen : (float) (bite.windup() - leap.left());
    }

    private void track(float delta, Self self, Foe foe) {
        double takeoff = bite(foe).leap();
        if (takeoff < 0) {
            leaps.remove(foe.ref());
            return;
        }
        double height = Performance.place(self, foe).y();
        Leap leap = leaps.computeIfAbsent(foe.ref(), ref -> new Leap(height));
        if (noticed.get(foe.ref()) < takeoff) {
            leap.ground(height);
        } else {
            leap.rise(delta, height);
        }
    }

    Alarm alarm(Self self, Foe foe) {
        float seen = seen(foe);
        if (seen <= 0 || !foe.ref().isValid()) {
            return null;
        }
        Vector3dc place = Performance.place(self, foe);
        Alarm alarm = new Alarm(foe, bite(foe), place, place.distance(self.position()), seen);
        return alarm.imminent() ? alarm : null;
    }

    Bite bite(Foe foe) {
        return foe.bite().swings().isEmpty() ? foe.bite() : foe.bite().swung(swings.getOrDefault(foe.ref(), 0));
    }

    private void follow(Self self, Ref<EntityStore> ref) {
        ChainingInteraction.Data chain =
            self.commands().getComponent(ref, ChainingInteraction.Data.getComponentType());
        int step = chain == null ? Combo.UNKNOWN : Combo.step(chain);
        if (step == Combo.UNKNOWN) {
            return;
        }
        swings.put(ref, step);
        float since = chain.getTimeSinceLastAttackInSeconds();
        if (since > 0 && noticed.get(ref) > since + RESTARTED) {
            noticed.put(ref, since);
        }
    }

    static double left(float seen, Bite bite, double distance) {
        return Math.max(bite.strikes(distance), REACTION_SECONDS) - seen;
    }

    static boolean dodgeNow(float seen, Bite bite, double distance) {
        double left = left(seen, bite, distance);
        return seen >= REACTION_SECONDS && left <= EARLY && left >= -LATE && threatens(bite, distance);
    }

    static boolean braces(float seen, Bite bite, double distance) {
        return left(seen, bite, distance) <= RAISING_LEAD;
    }

    static boolean spent(float seen, Bite bite) {
        return spent(seen, bite, 0);
    }

    static boolean spent(float seen, Bite bite, double distance) {
        return left(seen, bite, distance) < -AFTERMATH;
    }

    static boolean threatens(Bite bite, double distance) {
        return bite.ranged() || bite.shot() != null || bite.touches(distance);
    }

    static boolean staggers(Self self, Foe foe) {
        EffectControllerComponent effects =
            self.commands().getComponent(foe.ref(), EffectControllerComponent.getComponentType());
        return effects != null && has(effects, ELIGIBLE) && STUBBORN.stream().noneMatch(id -> has(effects, id));
    }

    private static boolean has(EffectControllerComponent effects, String id) {
        EntityEffect effect = EntityEffect.getAssetMap().getAsset(id);
        return effect != null && effects.hasEffect(effect);
    }
}
