package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import org.joml.Vector3i;

final class Gangway {
    static final double YARD = 24;
    static final double CLOSE = 2.6;
    private static final double CENTERED = 0.25;
    private static final double CLEAR = 2.4;
    private static final float PAUSE_SECONDS = 0.5f;
    private static final float PRESS_SECONDS = 6;
    private static final float LEAVE_SECONDS = 3;
    private static final int MAX_LEGS = 8;

    private final Kit kit;
    private Vector3i pad;
    private float waited;
    private int legs;

    Gangway(Kit kit) {
        this.kit = kit;
    }

    Vector3i pad() {
        return pad;
    }

    void aim(Vector3i place) {
        pad = new Vector3i(place);
        waited = 0;
        legs = 0;
    }

    boolean approach(Self self) {
        return away(self, pad) > YARD ? kit.legs().head(self.position(), pad.x, pad.y, pad.z)
            : kit.legs().stand(self.position(), cell -> Berth.faces(cell, pad));
    }

    Navigation.Progress walk(float delta, Self self, double range) {
        if (away(self, pad) <= range) {
            kit.legs().stop();
            return Navigation.Progress.ARRIVED;
        }
        return kit.legs().go(delta, self) != Navigation.Progress.MOVING && self.settled()
            && (++legs > MAX_LEGS || !approach(self)) ? Navigation.Progress.STUCK : Navigation.Progress.MOVING;
    }

    boolean paused(float delta, Self self) {
        kit.legs().rest(self);
        kit.legs().face(self, pad.x + 0.5, pad.y + 0.5, pad.z + 0.5);
        waited += delta;
        if (waited < PAUSE_SECONDS) {
            return false;
        }
        waited = 0;
        return true;
    }

    boolean press(float delta, Self self) {
        double dx = pad.x + 0.5 - self.position().x();
        double dz = pad.z + 0.5 - self.position().z();
        int before = (int) waited;
        waited += delta;
        if (Math.hypot(dx, dz) <= CENTERED) {
            kit.legs().rest(self);
        } else if ((int) waited > before) {
            kit.legs().hop(self);
        } else {
            kit.legs().nudge(delta, self, dx, dz);
        }
        return waited <= PRESS_SECONDS;
    }

    boolean leave(float delta, Self self) {
        waited += delta;
        if (away(self, pad) >= CLEAR || waited > LEAVE_SECONDS) {
            kit.legs().stop();
            return true;
        }
        kit.legs().nudge(delta, self, 0, self.position().z() < pad.z + 0.5 ? -1 : 1);
        return false;
    }

    static double away(Self self, Vector3i place) {
        return self.position().distance(place.x + 0.5, place.y, place.z + 0.5);
    }
}
