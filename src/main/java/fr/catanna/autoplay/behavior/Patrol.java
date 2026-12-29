package fr.catanna.autoplay.behavior;

final class Patrol {
    static final long PATROL_NANOS = 240_000_000_000L;
    static final long REST_NANOS = 120_000_000_000L;

    private long startedAt;
    private boolean started;

    boolean due(long now) {
        if (!started || now - startedAt >= PATROL_NANOS + REST_NANOS) {
            started = true;
            startedAt = now;
        }
        return now - startedAt < PATROL_NANOS;
    }
}
