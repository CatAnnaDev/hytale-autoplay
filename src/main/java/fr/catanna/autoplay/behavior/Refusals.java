package fr.catanna.autoplay.behavior;

import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3i;

final class Refusals {
    static final long MEMORY_NANOS = 180_000_000_000L;
    private static final double SPREAD = 2.5;

    private record Refusal(Vector3i place, double radius, long at) {}

    private final List<Refusal> refusals = new ArrayList<>();

    void add(Vector3i place, long now) {
        refusals.removeIf(refusal -> now - refusal.at() > MEMORY_NANOS);
        refusals.add(new Refusal(new Vector3i(place), SPREAD * (refusals.size() + 1), now));
    }

    boolean covers(int x, int y, int z, long now) {
        for (Refusal refusal : refusals) {
            if (now - refusal.at() <= MEMORY_NANOS && refusal.place().distance(x, y, z) < refusal.radius()) {
                return true;
            }
        }
        return false;
    }
}
