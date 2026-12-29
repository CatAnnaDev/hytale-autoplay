package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class Ground {
    static final long SEARCH_NANOS = 300_000_000_000L;
    static final long REST_NANOS = 600_000_000_000L;
    static final double LEASH = 128;
    private static final long PULSE_NANOS = 2_000_000_000L;

    private final Map<String, Long> spent = new HashMap<>();
    private MaterialQuantity goal;
    private boolean settled;
    private int x;
    private int z;
    private int left;
    private long searched;
    private long seenAt;

    void aim(MaterialQuantity total) {
        goal = total;
        settled = false;
    }

    void arrive(int atX, int atZ, long now) {
        x = atX;
        z = atZ;
        settled = goal != null;
        left = Integer.MAX_VALUE;
        searched = 0;
        seenAt = now;
    }

    boolean settled() {
        return settled;
    }

    MaterialQuantity goal() {
        return goal;
    }

    int x() {
        return x;
    }

    int z() {
        return z;
    }

    double away(double fromX, double fromZ) {
        return Math.hypot(fromX - x, fromZ - z);
    }

    boolean holds(List<MaterialQuantity> wanted, long now) {
        if (!settled) {
            return false;
        }
        int total = wanted.stream().mapToInt(MaterialQuantity::getQuantity).sum();
        if (total < left) {
            searched = 0;
        } else {
            searched += Math.min(now - seenAt, PULSE_NANOS);
        }
        left = total;
        seenAt = now;
        if (searched >= SEARCH_NANOS) {
            wanted.forEach(material -> spent.put(material.getItemId(), now));
        }
        settled = total > 0 && searched < SEARCH_NANOS;
        return settled;
    }

    boolean spent(String item, long now) {
        Long at = spent.get(item);
        return at != null && now - at < REST_NANOS;
    }
}
