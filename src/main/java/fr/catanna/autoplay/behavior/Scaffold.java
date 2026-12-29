package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Masonry;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import java.util.HashMap;
import java.util.Map;
import org.joml.Vector3i;

final class Scaffold {
    private static final float PLACE_SECONDS = 0.278f;
    private static final float PATIENCE_SECONDS = 8;
    private static final double CENTERED = 0.2;
    private static final int MAX_REPEATS = 2;

    private final Kit kit;
    private final Poise poise;
    private final Map<Vector3i, Integer> laid = new HashMap<>();
    private float spent;

    Scaffold(Kit kit) {
        this.kit = kit;
        poise = new Poise(kit, PLACE_SECONDS);
    }

    void reset() {
        spent = 0;
        poise.reset();
    }

    Navigation.Progress bridge(float delta, Self self, Vector3i floor) {
        if (exhausted(delta, self)) {
            return Navigation.Progress.STUCK;
        }
        if (self.settled() && poise.ready(delta, self, floor)) {
            return lay(self, floor);
        }
        return Navigation.Progress.MOVING;
    }

    Navigation.Progress raise(float delta, Self self, Vector3i feet) {
        if (exhausted(delta, self)) {
            return Navigation.Progress.STUCK;
        }
        double dx = feet.x + 0.5 - self.position().x();
        double dz = feet.z + 0.5 - self.position().z();
        if (self.settled() && Math.hypot(dx, dz) > CENTERED) {
            kit.legs().nudge(delta, self, dx, dz);
            return Navigation.Progress.MOVING;
        }
        kit.legs().face(self, feet.x + 0.5, feet.y, feet.z + 0.5);
        if (!self.settled()) {
            return self.position().y() >= feet.y + 1 ? lay(self, feet) : Navigation.Progress.MOVING;
        }
        kit.legs().hop(self);
        return Navigation.Progress.MOVING;
    }

    private boolean exhausted(float delta, Self self) {
        spent += delta;
        return spent > PATIENCE_SECONDS || !Masonry.holdBrick(self);
    }

    private Navigation.Progress lay(Self self, Vector3i cell) {
        if (laid.merge(cell, 1, Integer::sum) > MAX_REPEATS) {
            laid.clear();
            kit.voice().note("Autoplay stops laying the same block at %d %d %d".formatted(cell.x, cell.y, cell.z));
            return Navigation.Progress.STUCK;
        }
        boolean placed = Masonry.placeBrick(self, kit.blocks(), cell);
        kit.voice().note("Autoplay %s a block at %d %d %d".formatted(
            placed ? "lays" : "fails to lay", cell.x, cell.y, cell.z));
        return placed ? Navigation.Progress.MOVING : Navigation.Progress.STUCK;
    }
}
