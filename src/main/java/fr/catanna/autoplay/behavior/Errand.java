package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import org.joml.Vector3i;

final class Errand {
    private static final double PLANNED_REACH = 3.5;
    private static final double TRAVEL_RANGE = 16;
    private static final int MAX_LEGS = 6;
    private static final float PATIENCE_SECONDS = 60;
    private static final float SLOWEST_PACE = 2.5f;

    private final Kit kit;
    private final double bulk;
    private Vector3i place;
    private float walked;
    private float patience;
    private int legs;

    Errand(Kit kit) {
        this(kit, 0);
    }

    Errand(Kit kit, double bulk) {
        this.kit = kit;
        this.bulk = bulk;
    }

    boolean begin(Self self, Vector3i target) {
        place = target;
        walked = 0;
        patience = PATIENCE_SECONDS + (float) distance(self) / SLOWEST_PACE;
        legs = 0;
        return near(self) || route(self);
    }

    Navigation.Progress advance(float delta, Self self) {
        if (near(self) && self.settled()) {
            kit.legs().stop();
            kit.legs().rest(self);
            return Navigation.Progress.ARRIVED;
        }
        kit.marker().block(self, place);
        walked += delta;
        Navigation.Progress progress = kit.legs().go(delta, self);
        if (progress == Navigation.Progress.MOVING || !self.settled()) {
            return walked > patience ? Navigation.Progress.STUCK : Navigation.Progress.MOVING;
        }
        return ++legs <= MAX_LEGS && route(self) ? Navigation.Progress.MOVING : Navigation.Progress.STUCK;
    }

    private boolean route(Self self) {
        return distance(self) > TRAVEL_RANGE
            ? kit.legs().head(self.position(), place.x, place.y, place.z)
            : kit.legs().stand(self.position(), step -> (step.x() != place.x || step.z() != place.z)
                && Poise.reaches(kit, step.x() + 0.5, step.y(), step.z() + 0.5, place, PLANNED_REACH, bulk))
                || kit.legs().head(self.position(), place.x, place.y, place.z);
    }

    private boolean near(Self self) {
        return Poise.reaches(kit, self.position().x(), self.position().y(), self.position().z(), place,
            Poise.REACH, bulk);
    }

    private double distance(Self self) {
        return self.position().distance(place.x + 0.5, place.y, place.z + 0.5);
    }
}
