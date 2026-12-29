package fr.catanna.autoplay.behavior;

import java.util.HashMap;
import java.util.Map;

final class Dread {
    private static final long MEMORY_NANOS = 180_000_000_000L;

    private final Map<String, Long> feared = new HashMap<>();

    void learn(String role) {
        feared.put(role, System.nanoTime());
    }

    boolean of(String role) {
        Long at = feared.get(role);
        return at != null && System.nanoTime() - at < MEMORY_NANOS;
    }
}
