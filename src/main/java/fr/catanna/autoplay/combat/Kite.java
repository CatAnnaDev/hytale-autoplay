package fr.catanna.autoplay.combat;

import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import java.util.List;
import org.joml.Vector3dc;

public final class Kite {
    private static final double SLOW = 3.5;
    private static final double CLOSE = 5.5;
    private static final double FAR = 10;
    private static final double EASED = 8;

    private final Navigation legs;
    private final Combat weapons;
    private boolean retreating;

    Kite(Navigation legs, Combat weapons) {
        this.legs = legs;
        this.weapons = weapons;
    }

    static boolean suits(Foe foe) {
        return foe.hunting() && !foe.bite().ranged() && foe.speed() > 0 && foe.speed() <= SLOW;
    }

    public static List<Foe> eased(List<Foe> foes, boolean armed) {
        return armed ? foes.stream().map(foe -> suits(foe) ? foe.paced(EASED) : foe).toList() : foes;
    }

    boolean retreats(double distance) {
        retreating = distance < (retreating ? FAR : CLOSE);
        return retreating;
    }

    boolean act(float delta, Self self, Foe foe, Vector3dc place, double distance) {
        if (!suits(foe) || !weapons.shoots(self)) {
            return false;
        }
        double dx = self.position().x() - place.x();
        double dz = self.position().z() - place.z();
        double flat = Math.max(Math.hypot(dx, dz), 1e-6);
        boolean room = Sidestep.room(legs.terrain(), self.position(), dx / flat, dz / flat) > 1;
        if (retreats(distance) && room) {
            legs.stop();
            legs.strafe(delta, self, dx, dz, 1);
            return true;
        }
        if (!weapons.shoot(delta, self, legs.terrain(), foe, distance, true)) {
            return false;
        }
        legs.stop();
        if (room) {
            legs.strafe(delta, self, dx, dz, Weave.DRAWN_SHARE);
        } else {
            legs.rest(self);
        }
        return true;
    }
}
