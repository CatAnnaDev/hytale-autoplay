package fr.catanna.autoplay.motion;

import com.hypixel.hytale.protocol.FluidFXMovementSettings;
import com.hypixel.hytale.protocol.MovementSettings;
import com.hypixel.hytale.server.core.asset.type.fluidfx.config.FluidFX;
import fr.catanna.autoplay.world.Terrain.Cell;
import fr.catanna.autoplay.world.Terrain;
import org.joml.Vector3dc;

final class Buoyancy {
    static final double UNGUIDED = Double.NaN;

    private static final String WATER = "Water";
    private static final double FLOAT = 0.3;
    private static final double FIRMNESS = 5;
    private static final double BANK = 1.2;
    private static final double EAGERNESS = 25;
    private static final double HEAVE = 1.5;
    private static final double KEPT = 0.9;
    private static final int DEEPEST = 48;

    private Buoyancy() {}

    static FluidFXMovementSettings water() {
        FluidFX effect = FluidFX.getAssetMap().getAsset(WATER);
        return effect == null || effect.getMovementSettings() == null
            ? new FluidFXMovementSettings() : effect.getMovementSettings();
    }

    static PathFinder.Step standing(Terrain terrain, Vector3dc position) {
        int x = (int) Math.floor(position.x());
        int z = (int) Math.floor(position.z());
        return new PathFinder.Step(x,
            surface(terrain, x, terrain.footing(position.x(), position.y(), position.z()), z), z);
    }

    static int surface(Terrain terrain, int x, int y, int z) {
        if (terrain.at(x, y, z) != Cell.WATER) {
            return y;
        }
        int top = y;
        while (top - y < DEEPEST && terrain.at(x, top + 1, z) == Cell.WATER) {
            top++;
        }
        return terrain.at(x, top + 1, z) == Cell.OPEN ? top : y;
    }

    static double rise(Terrain terrain, PathFinder.Step next, double feet) {
        double height = terrain.at(next.x(), next.y(), next.z()) == Cell.WATER ? next.y() + FLOAT : next.y();
        return height - feet;
    }

    static double apart(Terrain terrain, Vector3dc position, PathFinder.Step step) {
        boolean swimming = terrain.at((int) Math.floor(position.x()), (int) Math.floor(position.y()),
            (int) Math.floor(position.z())) == Cell.WATER;
        return position.distance(step.x() + 0.5, swimming ? position.y() : step.y(), step.z() + 0.5);
    }

    static boolean surfaced(double rise) {
        return rise <= BANK;
    }

    static double thrust(boolean grounded, double rising, Motion motion, MovementSettings settings,
                         FluidFXMovementSettings water) {
        double lift = lift(motion.rise(), water);
        if (surfaced(motion.rise())) {
            return motion.jump() ? settings.swimJumpForce : lift;
        }
        return Double.isNaN(motion.rise()) ? lift : grounded ? settings.jumpForce : Math.max(lift, rising * KEPT);
    }

    static double lift(double rise, FluidFXMovementSettings water) {
        return Double.isNaN(rise) ? water.swimUpSpeed
            : Math.clamp(rise * FIRMNESS + Math.clamp(rise * EAGERNESS, 0, HEAVE), water.swimDownSpeed, water.swimUpSpeed);
    }
}
