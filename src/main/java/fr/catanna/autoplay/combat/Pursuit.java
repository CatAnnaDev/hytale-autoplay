package fr.catanna.autoplay.combat;

import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import org.joml.Vector3dc;

final class Pursuit {
    private static final float ROUTE_SECONDS = 0.6f;
    private static final float DETOUR_SECONDS = 3;
    private static final float HOLD_SECONDS = 4;
    private static final int MAX_DETOURS = 2;
    private static final double NEAR = Combat.REACH * Math.sqrt(0.7) - Sweep.BODY;

    private final Navigation legs;
    private final Awareness threats;
    private final Combat weapons;
    private float untilRoute;
    private float held;
    private boolean cornered;
    private int detours;

    Pursuit(Navigation legs, Awareness threats, Combat weapons) {
        this.legs = legs;
        this.threats = threats;
        this.weapons = weapons;
    }

    void reset() {
        untilRoute = 0;
        held = 0;
        cornered = false;
        detours = 0;
    }

    void tick(float delta) {
        untilRoute -= delta;
    }

    void reroute() {
        untilRoute = 0;
    }

    boolean cornered() {
        return cornered;
    }

    boolean chase(float delta, Self self, Foe rival, Vector3dc place, double girth) {
        weapons.lower(self);
        if ((untilRoute <= 0 || legs.arrived()) && self.states().onGround) {
            untilRoute = ROUTE_SECONDS;
            double near = NEAR + girth;
            boolean direct = legs.reach(self.position(), step -> place.distanceSquared(
                step.x() + 0.5, step.y(), step.z() + 0.5) < near * near);
            cornered = !direct;
            held = direct ? 0 : held + ROUTE_SECONDS;
            if (awaits(rival, held)) {
                legs.stop();
                return false;
            }
            detours = direct ? 0 : detours + 1;
            if (detours > MAX_DETOURS) {
                detours = 0;
                legs.stop();
                threats.shun(rival);
                return true;
            }
            if (!direct && legs.head(self.position(), (int) Math.floor(place.x()),
                (int) Math.floor(place.y()), (int) Math.floor(place.z()))) {
                untilRoute = DETOUR_SECONDS;
            }
        }
        if (awaits(rival, held)) {
            return false;
        }
        legs.go(delta, self);
        return true;
    }

    static boolean awaits(Foe rival, float held) {
        return held > 0 && held < HOLD_SECONDS && rival.hunting() && !rival.bite().ranged();
    }
}
