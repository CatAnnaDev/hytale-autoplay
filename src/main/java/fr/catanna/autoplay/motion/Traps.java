package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Region;
import java.util.HashMap;
import java.util.Map;

final class Traps {
    private static final int MAX_TRAPS = 6;
    private static final int FORGIVEN = 3;
    private static final long TRAP_NANOS = 20_000_000_000L;

    private final Map<PathFinder.Step, Long> expiries = new HashMap<>();
    private int strays;

    void clear() {
        expiries.clear();
        strays = 0;
    }

    void set(PathFinder.Step step) {
        expiries.put(step, System.nanoTime() + TRAP_NANOS);
    }

    boolean hopeless() {
        return expiries.size() > MAX_TRAPS;
    }

    boolean strayedTooOften() {
        return ++strays % FORGIVEN == 0;
    }

    void mark(Region region) {
        long now = System.nanoTime();
        expiries.values().removeIf(expiry -> expiry < now);
        expiries.keySet().forEach(trap -> region.block(trap.x(), trap.y(), trap.z()));
    }
}
