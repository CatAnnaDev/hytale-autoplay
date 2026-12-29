package fr.catanna.autoplay.behavior;

import org.joml.Vector3d;
import org.joml.Vector3dc;

final class Vigil {
    private static final double ROOM = 5;

    private final Vector3d anchor = new Vector3d(Double.NaN);
    private final float patience;
    private int wealth;
    private float idle;

    Vigil(float patience) {
        this.patience = patience;
    }

    boolean stalled(float delta, Vector3dc position, int belongings) {
        if (belongings != wealth || !(anchor.distance(position) < ROOM)) {
            anchor.set(position);
            wealth = belongings;
            idle = 0;
            return false;
        }
        idle += delta;
        if (idle < patience) {
            return false;
        }
        idle = 0;
        return true;
    }
}
