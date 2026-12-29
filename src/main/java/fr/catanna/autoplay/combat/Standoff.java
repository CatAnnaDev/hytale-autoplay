package fr.catanna.autoplay.combat;

import org.joml.Vector3d;
import org.joml.Vector3dc;

final class Standoff {
    private static final float PATIENCE_SECONDS = 6;
    private static final double MOVED = 2;

    private final Vector3d anchor = new Vector3d(Double.NEGATIVE_INFINITY);
    private final Vector3d last = new Vector3d();
    private float idle;

    void reset() {
        idle = 0;
    }

    boolean pointless(float delta, Vector3dc position, boolean engaged) {
        if (engaged || !(anchor.distance(position) <= MOVED)) {
            anchor.set(position);
            idle = 0;
        }
        last.set(position);
        idle += delta;
        return idle > PATIENCE_SECONDS;
    }

    boolean sways(float delta, Vector3dc position) {
        anchor.add(position.x() - last.x, position.y() - last.y, position.z() - last.z);
        last.set(position);
        idle += delta;
        return idle > PATIENCE_SECONDS;
    }
}
