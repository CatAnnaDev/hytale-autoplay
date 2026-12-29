package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Cover;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import org.joml.Vector3i;

final class Homecoming implements Behavior {
    private static final float LOOK_SECONDS = 1;
    private static final long REFUSAL_NANOS = 60_000_000_000L;
    private static final int SKY = 60;
    private static final int DEEPEST = 200;

    private final Kit kit;
    private Vector3i surface;
    private boolean returning;
    private float untilLook;
    private long failedAt = System.nanoTime() - REFUSAL_NANOS;

    Homecoming(Kit kit) {
        this.kit = kit;
    }

    boolean begin(Self self) {
        Vector3i here = cell(self);
        if (System.nanoTime() - failedAt < REFUSAL_NANOS || underSky(self)
            || !Cover.buried(kit.legs().terrain(), here.x, here.y, here.z)) {
            return false;
        }
        surface = surface == null ? above(self) : surface;
        if (surface == null) {
            return false;
        }
        returning = kit.legs().head(self.position(), surface.x, surface.y, surface.z);
        return returning;
    }

    @Override
    public boolean act(float delta, Self self) {
        untilLook -= delta;
        if (untilLook <= 0 && self.settled()) {
            untilLook = LOOK_SECONDS;
            if (underSky(self)) {
                surface = cell(self);
            }
        }
        if (!returning) {
            return false;
        }
        kit.marker().block(self, surface);
        Navigation.Progress progress = kit.legs().go(delta, self);
        if (progress == Navigation.Progress.MOVING || !self.settled()) {
            return true;
        }
        if (progress != Navigation.Progress.ARRIVED) {
            failedAt = System.nanoTime();
            surface = null;
        }
        interrupt();
        return true;
    }

    @Override
    public void interrupt() {
        returning = false;
        kit.legs().stop();
    }

    private Vector3i above(Self self) {
        Vector3i here = cell(self);
        Terrain terrain = kit.legs().terrain();
        for (int height = here.y + 1; height < here.y + DEEPEST; height++) {
            if (terrain.standable(here.x, height, here.z) && !Cover.buried(terrain, here.x, height, here.z)) {
                return new Vector3i(here.x, height, here.z);
            }
        }
        return null;
    }

    private boolean underSky(Self self) {
        Vector3i here = cell(self);
        Terrain terrain = kit.legs().terrain();
        for (int height = 2; height < SKY; height++) {
            if (terrain.at(here.x, here.y + height, here.z).solid()) {
                return false;
            }
        }
        return true;
    }

    private static Vector3i cell(Self self) {
        return new Vector3i((int) Math.floor(self.position().x()), (int) Math.floor(self.position().y() + 0.2),
            (int) Math.floor(self.position().z()));
    }
}
