package fr.catanna.autoplay.combat;

import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import java.util.List;
import org.joml.Vector3dc;

final class Ebb {
    static final float YIELD_SECONDS = 2.5f;
    private static final double RANGE = 7;
    private static final double CHEST_HEIGHT = 0.8;

    private final Navigation legs;
    private final Awareness threats;
    private float yielded;

    Ebb(Navigation legs, Awareness threats) {
        this.legs = legs;
        this.threats = threats;
    }

    void reset() {
        yielded = 0;
    }

    boolean yields(float delta, Foe rival, double distance, double reach) {
        if (!rival.rushes() || distance <= reach || distance >= Archery.RUSHED || yielded >= YIELD_SECONDS) {
            return false;
        }
        yielded += delta;
        return true;
    }

    void recede(float delta, Self self, List<Foe> foes) {
        Foe nearest = foes.getFirst();
        for (Foe foe : foes) {
            nearest = foe.hunting() && (!nearest.hunting() || foe.distance() < nearest.distance()) ? foe : nearest;
        }
        Vector3dc place = threats.locate(self, nearest);
        double dx = self.position().x() - place.x();
        double dz = self.position().z() - place.z();
        double flat = Math.max(Math.hypot(dx, dz), 1e-6);
        legs.stop();
        legs.face(self, place.x(), place.y() + CHEST_HEIGHT, place.z());
        if (flat < RANGE && Sidestep.room(legs.terrain(), self.position(), dx / flat, dz / flat) > 1) {
            legs.sidle(delta, self, dx, dz);
        } else {
            legs.rest(self);
        }
    }
}
