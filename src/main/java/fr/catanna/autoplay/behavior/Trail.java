package fr.catanna.autoplay.behavior;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import org.joml.Vector3dc;
import org.joml.Vector3i;

final class Trail {
    private record Sighting(Vector3i place, long seenAt) {}

    private static final int CELL_BITS = 5;
    private static final long LIFESPAN_NANOS = 1_200_000_000_000L;

    private static final long BARRED_NANOS = 240_000_000_000L;

    private final Map<String, Map<Long, Sighting>> sightings = new HashMap<>();
    private final Map<Long, Long> barred = new HashMap<>();

    void remember(String role, Vector3dc place, long now) {
        Vector3i spot = new Vector3i((int) Math.floor(place.x()), (int) Math.floor(place.y()),
            (int) Math.floor(place.z()));
        sightings.computeIfAbsent(role, key -> new HashMap<>()).put(cell(spot), new Sighting(spot, now));
    }

    Vector3i nearest(Set<String> roles, Vector3dc from, double range, long now) {
        Vector3i best = null;
        double closest = range * range;
        for (String role : roles) {
            Iterator<Sighting> known = sightings.getOrDefault(role, Map.of()).values().iterator();
            while (known.hasNext()) {
                Sighting sighting = known.next();
                if (now - sighting.seenAt > LIFESPAN_NANOS) {
                    known.remove();
                    continue;
                }
                Vector3i place = sighting.place;
                if (now < barred.getOrDefault(cell(place), now)) {
                    continue;
                }
                double distance = from.distanceSquared(place.x, place.y, place.z);
                if (distance < closest) {
                    closest = distance;
                    best = place;
                }
            }
        }
        return best;
    }

    void bar(Vector3i place, long now) {
        barred.put(cell(place), now + BARRED_NANOS);
    }

    void forget(Set<String> roles, Vector3i place) {
        long cell = cell(place);
        for (String role : roles) {
            Map<Long, Sighting> known = sightings.get(role);
            if (known != null) {
                known.remove(cell);
            }
        }
    }

    private static long cell(Vector3i place) {
        return (long) (place.x >> CELL_BITS) << 32 | (place.z >> CELL_BITS) & 0xFFFFFFFFL;
    }
}
