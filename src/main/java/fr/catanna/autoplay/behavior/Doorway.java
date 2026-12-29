package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import org.joml.Vector3i;

final class Doorway {
    private static final double CLOSE = 2.6;
    private static final double CENTERED = 0.25;
    private static final float LIMIT_SECONDS = 120;
    private static final float PRESS_SECONDS = 6;
    private static final int MAX_LEGS = 6;

    private final Kit kit;
    private Vector3i pad;
    private float spent;
    private float pressed;
    private int legs;

    Doorway(Kit kit) {
        this.kit = kit;
    }

    void begin(Self self, Vector3i target) {
        pad = target;
        kit.legs().terrain().admit(true);
        spent = 0;
        pressed = 0;
        legs = 0;
        kit.legs().head(self.position(), pad.x, pad.y, pad.z);
    }

    Navigation.Progress advance(float delta, Self self) {
        spent += delta;
        if (spent > LIMIT_SECONDS || pressed > PRESS_SECONDS) {
            return Navigation.Progress.STUCK;
        }
        kit.marker().block(self, pad);
        double dx = pad.x + 0.5 - self.position().x();
        double dz = pad.z + 0.5 - self.position().z();
        double gap = Math.hypot(dx, dz);
        if (gap > CLOSE) {
            Navigation.Progress progress = kit.legs().go(delta, self);
            if (progress == Navigation.Progress.MOVING || !self.settled()) {
                return Navigation.Progress.MOVING;
            }
            if (++legs > MAX_LEGS) {
                return Navigation.Progress.STUCK;
            }
            kit.legs().head(self.position(), pad.x, pad.y, pad.z);
            return Navigation.Progress.MOVING;
        }
        kit.legs().stop();
        pressed += delta;
        if (gap > CENTERED) {
            kit.legs().nudge(delta, self, dx, dz);
        } else {
            kit.legs().rest(self);
        }
        return Navigation.Progress.MOVING;
    }
}
