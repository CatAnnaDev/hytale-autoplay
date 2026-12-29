package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Terrain;
import org.joml.Vector3d;
import org.joml.Vector3dc;

public final class Reckoning {
    private static final int TRUSTED_TICKS = 3;
    private static final double HALF_WIDTH = 0.3;
    private static final double KNEE = 0.6;

    private final Vector3d reported = new Vector3d(Double.NaN);
    private final Vector3d estimate = new Vector3d();
    private int trusted;

    public Vector3dc update(Vector3dc position, Vector3dc velocity, boolean stale, boolean grounded, float delta,
                             Terrain terrain) {
        trusted = stale ? TRUSTED_TICKS : trusted - 1;
        if (trusted <= 0 || !reported.equals(position)) {
            reported.set(position);
            estimate.set(position);
        } else {
            double forwardX = delta * velocity.x();
            double forwardZ = delta * velocity.z();
            estimate.add(blocked(terrain, forwardX, 0) ? 0 : forwardX, grounded ? 0 : delta * velocity.y(), 0);
            estimate.add(0, 0, blocked(terrain, 0, forwardZ) ? 0 : forwardZ);
        }
        return estimate;
    }

    private boolean blocked(Terrain terrain, double dx, double dz) {
        return terrain != null && dx + dz != 0
            && (shoulder(terrain, dx, dz, HALF_WIDTH) || shoulder(terrain, dx, dz, -HALF_WIDTH));
    }

    private boolean shoulder(Terrain terrain, double dx, double dz, double aside) {
        return terrain.at(
            (int) Math.floor(estimate.x + dx + (dx == 0 ? aside : Math.signum(dx) * HALF_WIDTH)),
            (int) Math.floor(estimate.y + KNEE),
            (int) Math.floor(estimate.z + dz + (dz == 0 ? aside : Math.signum(dz) * HALF_WIDTH))).solid();
    }
}
