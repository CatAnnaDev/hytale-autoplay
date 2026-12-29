package fr.catanna.autoplay.combat;

import org.joml.Vector3d;
import org.joml.Vector3dc;

record Ballistics(double speed, double gravity, double terminalSpeed) {
    private static final int REFINEMENTS = 4;

    double flight(double distance) {
        double drag = gravity / (terminalSpeed * terminalSpeed);
        return Math.expm1(drag * distance) / (drag * speed);
    }

    Vector3d aim(Vector3dc muzzle, Vector3dc target, Vector3dc motion, double latency) {
        Vector3d point = new Vector3d(target);
        for (int pass = 0; pass < REFINEMENTS; pass++) {
            double seconds = flight(point.distance(muzzle));
            point.set(motion).mul(seconds + latency).add(target).add(0, gravity * seconds * seconds / 2, 0);
        }
        return point;
    }
}
