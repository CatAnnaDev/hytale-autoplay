package fr.catanna.autoplay.motion;

import java.util.List;
import org.joml.Vector3dc;
import org.joml.Vector3i;

public record Crossing(Vector3i from, Vector3i to) {
    static final double CROSSING = 25;

    public static Crossing best(List<Crossing> passages, Vector3dc position, int x, int z) {
        Crossing best = null;
        double least = Math.hypot(position.x() - x, position.z() - z);
        for (Crossing passage : passages) {
            double length = passage.length(position, x, z);
            if (length < least) {
                least = length;
                best = passage;
            }
        }
        return best;
    }

    private double length(Vector3dc position, int x, int z) {
        return Math.hypot(position.x() - from.x, position.z() - from.z) + CROSSING + Math.hypot(to.x - x, to.z - z);
    }
}
