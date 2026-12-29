package fr.catanna.autoplay.combat;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class Triage {
    private static final class Effort {
        private float health = Float.POSITIVE_INFINITY;
        private double closest = Double.POSITIVE_INFINITY;
        private float futile;
        private float aside;
    }

    static final float PATIENCE_SECONDS = 6;
    static final float LAST_PATIENCE_SECONDS = 20;
    private static final double PRESSING = 6;
    static final float ASIDE_SECONDS = 12;
    private static final double CONTACT = 3.5;
    private static final double GAINED = 1;
    private static final double WARY_SHARE = 0.4;
    private static final double STRIKING_SHARE = 2;
    private static final double LOYALTY = 2;
    private static final double INTERCEPTED = 0.3;
    private static final double ARM = 4.5;
    private static final double SPRINT = 7;

    private final Map<Ref<EntityStore>, Effort> efforts = new HashMap<>();
    private int wounds;
    private Ref<EntityStore> pursued;

    void reset() {
        efforts.clear();
        pursued = null;
    }

    Foe pick(float delta, List<Foe> foes, Foe current, double damagePerSecond) {
        efforts.values().forEach(effort -> effort.aside -= delta);
        List<Foe> worthy = foes.stream().filter(foe -> !aside(foe)).toList();
        if (worthy.isEmpty()) {
            return null;
        }
        Foe best = choose(worthy, current, damagePerSecond);
        if (best == null) {
            return null;
        }
        if (pursued != best.ref() || pursued == null) {
            pursued = best.ref();
            begin(best);
        }
        boolean alone = worthy.size() == 1 && pressed(worthy);
        return gives(delta, best, alone ? LAST_PATIENCE_SECONDS : PATIENCE_SECONDS)
            ? pick(0, foes, null, damagePerSecond) : best;
    }

    int wounds() {
        return wounds;
    }

    void engaged(Foe foe) {
        effort(foe).futile = 0;
    }

    boolean aside(Foe foe) {
        Effort effort = efforts.get(foe.ref());
        return effort != null && effort.aside > 0 && foe.distance() > CONTACT;
    }

    private void begin(Foe foe) {
        Effort effort = effort(foe);
        effort.closest = foe.distance();
        effort.futile = 0;
    }

    private boolean gives(float delta, Foe foe, float patience) {
        Effort effort = effort(foe);
        boolean gained = foe.health() < effort.health || foe.distance() < effort.closest - GAINED
            || foe.distance() <= PRESSING;
        wounds += foe.health() < effort.health && effort.health < Float.POSITIVE_INFINITY ? 1 : 0;
        effort.health = foe.health();
        effort.closest = gained ? Math.min(effort.closest, foe.distance()) : effort.closest;
        effort.futile = gained ? 0 : effort.futile + delta;
        if (effort.futile < patience) {
            return false;
        }
        effort.futile = 0;
        effort.closest = Double.POSITIVE_INFINITY;
        effort.aside = ASIDE_SECONDS;
        return true;
    }

    private Effort effort(Foe foe) {
        return efforts.computeIfAbsent(foe.ref(), key -> new Effort());
    }

    static Foe choose(List<Foe> foes, Foe current, double damagePerSecond) {
        Foe best = null;
        double highest = Double.NEGATIVE_INFINITY;
        boolean assaulted = foes.stream().anyMatch(Foe::hunting);
        boolean mobbed = foes.stream().anyMatch(foe -> foe.hunting() && foe.distance() < CONTACT);
        for (Foe foe : foes) {
            if (assaulted && !foe.hunting() || mobbed && foe.distance() > ARM) {
                continue;
            }
            double worth = worth(foe, damagePerSecond) * (foe.rushes() || !intercepted(foe, foes) ? 1 : INTERCEPTED)
                * (current != null && foe.ref() == current.ref() ? LOYALTY : 1);
            if (worth > highest) {
                highest = worth;
                best = foe;
            }
        }
        return best;
    }

    private static double worth(Foe foe, double damagePerSecond) {
        double seconds = Math.max(0, foe.distance() - Combat.REACH) / (Weave.STRIDE + (foe.rushes() ? foe.speed() : 0))
            + foe.health() / Math.max(1, damagePerSecond);
        return foe.bite().perSecond(foe.distance()) * (foe.striking() ? STRIKING_SHARE : foe.hunting() ? 1 : WARY_SHARE) / Math.max(seconds, 0.1);
    }

    static boolean intercepted(Foe shooter, List<Foe> foes) {
        double own = Math.max(0, shooter.distance() - Combat.REACH) / SPRINT;
        for (Foe foe : foes) {
            if (foe != shooter && foe.rushes() && foe.speed() > 0 && foe.distance() < shooter.distance()
                && Math.max(0, foe.distance() - Combat.REACH) / foe.speed() < own) {
                return true;
            }
        }
        return false;
    }

    static boolean pressed(List<Foe> foes) {
        return foes.stream().anyMatch(foe -> foe.striking() || foe.hunting() && foe.bite().flies(foe.distance()));
    }

    String tell(List<Foe> foes) {
        List<String> left = foes.stream().filter(this::aside).map(Foe::name).distinct().toList();
        return left.isEmpty() ? "" : ", laisse " + String.join(", ", left);
    }
}
