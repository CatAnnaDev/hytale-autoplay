package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class TrackTest {
    private static final double TICK = 1.0 / 30;

    private static Track run(int ticks) {
        Track track = new Track();
        for (int tick = 0; tick < ticks; tick++) {
            track.add(tick == 0 ? 0 : TICK, new Vector3d(7 * tick * TICK, 0, 0));
        }
        return track;
    }

    @Test
    void readsTheSpeedOfARunner() {
        Track track = run(60);
        assertEquals(7, track.velocity().x, 0.01);
        assertTrue(track.steady());
    }

    @Test
    void waitsWhileTheTargetChangesItsMind() {
        Track track = run(60);
        double turnedAt = 7 * 59 * TICK;
        for (int tick = 1; tick <= 4; tick++) {
            track.add(TICK, new Vector3d(turnedAt, 0, 7 * tick * TICK));
        }
        assertFalse(track.steady());
        assertEquals(7, track.velocity().z, 0.01);
        for (int tick = 5; tick <= 14; tick++) {
            track.add(TICK, new Vector3d(turnedAt, 0, 7 * tick * TICK));
        }
        assertTrue(track.steady());
    }

    @Test
    void knowsNothingYet() {
        Track track = new Track();
        assertEquals(0, track.velocity().length(), 1e-9);
        track.add(0, new Vector3d(3, 0, 3));
        assertEquals(0, track.velocity().length(), 1e-9);
    }
}
