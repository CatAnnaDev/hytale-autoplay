package fr.catanna.autoplay.combat;

import org.joml.Vector2d;
import org.joml.Vector3d;
import org.joml.Vector3dc;

record Dart(Vector3dc place, Vector3dc velocity, double age) {
    static final double CLEAR = 0.9;

    private static final double NOTICED = 0.1;
    private static final double HORIZON = 1.5;
    private static final double SLOWEST = 5;
    private static final double TALL = 1.5;
    private static final double CENTRE = 0.9;
    private static final double START = 0.05;

    double arrival(Vector3dc own) {
        Vector3d gap = new Vector3d(own).add(0, CENTRE, 0).sub(place);
        return gap.dot(velocity) / Math.max(1e-6, velocity.lengthSquared());
    }

    double aside(Vector3dc own) {
        double flat = Math.max(1e-6, Math.hypot(velocity.x(), velocity.z()));
        return ((own.x() - place.x()) * -velocity.z() + (own.z() - place.z()) * velocity.x()) / flat;
    }

    boolean threatens(Vector3dc own) {
        double arrival = arrival(own);
        return age >= NOTICED && velocity.length() >= SLOWEST && arrival > 0 && arrival < HORIZON
            && Math.abs(aside(own)) < CLEAR
            && Math.abs(place.y() + velocity.y() * arrival - own.y() - CENTRE) < TALL;
    }

    boolean unavoidable(Vector3dc own, double pace) {
        return (CLEAR - Math.abs(aside(own))) / Math.max(0.1, pace) + START > arrival(own);
    }

    Vector2d away(int side) {
        double flat = Math.max(1e-6, Math.hypot(velocity.x(), velocity.z()));
        return new Vector2d(-velocity.z() / flat * side, velocity.x() / flat * side);
    }
}
