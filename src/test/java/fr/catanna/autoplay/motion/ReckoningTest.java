package fr.catanna.autoplay.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.world.Terrain;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class ReckoningTest {
    private final Reckoning reckoning = new Reckoning();
    private final Vector3d start = new Vector3d(10, 64, 10);
    private final Vector3d velocity = new Vector3d(6, 0, 0);

    @Test
    void keepsMovingWhileReportsAreStale() {
        reckoning.update(start, velocity, false, true, 0.1f, null);
        reckoning.update(start, velocity, true, true, 0.1f, null);
        assertEquals(11.2, reckoning.update(start, velocity, true, true, 0.1f, null).x(), 1e-6);
    }

    @Test
    void trustsEveryNewReport() {
        reckoning.update(start, velocity, false, true, 0.1f, null);
        reckoning.update(start, velocity, true, true, 0.1f, null);
        assertEquals(10.4, reckoning.update(new Vector3d(10.4, 64, 10), velocity, true, true, 0.1f, null).x(), 1e-6);
    }

    @Test
    void neverStepsBackWhenTheReportLagsBehindTheAcknowledgement() {
        reckoning.update(start, velocity, false, true, 0.1f, null);
        reckoning.update(start, velocity, true, true, 0.1f, null);
        assertEquals(11.2, reckoning.update(start, velocity, false, true, 0.1f, null).x(), 1e-6);
    }

    @Test
    void believesALastingSilence() {
        reckoning.update(start, velocity, false, true, 0.1f, null);
        reckoning.update(start, velocity, true, true, 0.1f, null);
        for (int tick = 0; tick < 4; tick++) {
            reckoning.update(start, velocity, false, true, 0.1f, null);
        }
        assertEquals(10, reckoning.update(start, velocity, false, true, 0.1f, null).x(), 1e-6);
    }

    @Test
    void neverSinksIntoTheGroundItStandsOn() {
        Vector3d pressed = new Vector3d(0, -0.5, 0);
        reckoning.update(start, pressed, false, true, 0.1f, null);
        for (int tick = 0; tick < 50; tick++) {
            reckoning.update(start, pressed, true, true, 0.1f, null);
        }
        assertEquals(64, reckoning.update(start, pressed, true, true, 0.1f, null).y(), 1e-9);
        assertEquals(63.95, reckoning.update(start, pressed, true, false, 0.1f, null).y(), 1e-9);
    }

    @Test
    void neverWalksThroughAWall() {
        Terrain wall = (x, y, z) -> x >= 11 || y < 64 ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;
        reckoning.update(start, velocity, false, true, 0.1f, wall);
        for (int tick = 0; tick < 20; tick++) {
            reckoning.update(start, velocity, true, true, 0.03f, wall);
        }
        assertTrue(reckoning.update(start, velocity, true, true, 0.03f, wall).x() <= 10.7);
    }

    @Test
    void aShoulderAgainstTheDoorFrameStopsTheBody() {
        Terrain frame = (x, y, z) -> y < 64 || x == 11 && z != 10 ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;
        Vector3d aside = new Vector3d(10.6, 64, 10.1);
        reckoning.update(aside, velocity, false, true, 0.03f, frame);
        assertEquals(10.6, reckoning.update(aside, velocity, true, true, 0.03f, frame).x(), 1e-6);
        Vector3d centred = new Vector3d(10.6, 64, 10.5);
        reckoning.update(centred, velocity, false, true, 0.03f, frame);
        assertEquals(10.78, reckoning.update(centred, velocity, true, true, 0.03f, frame).x(), 1e-6);
    }
}
