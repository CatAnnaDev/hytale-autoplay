package fr.catanna.autoplay.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class FlightTest {
    private static final double TICK = 1.0 / 30;
    private static final double FULL = 11.8;

    @Test
    void springsJustHighEnoughForOneBlock() {
        double spring = Flight.spring(1, FULL);
        double apex = spring * spring / (2 * Flight.GRAVITY);
        assertTrue(spring < FULL);
        assertEquals(1.4, apex, 1e-9);
        assertEquals(FULL, Flight.spring(0, FULL));
        assertEquals(FULL, Flight.spring(2, FULL));
    }

    @Test
    void keepsItsPaceWhenTheWayGoesOn() {
        Vector3d velocity = new Vector3d(5.5, 9, 0);
        assertEquals(5.5, fly(velocity, 12, 1).x, 1.6);
        assertTrue(velocity.x > 5);
    }

    @Test
    void landsOnANarrowTarget() {
        for (double distance : new double[] {1.5, 2, 2.6}) {
            assertEquals(distance, fly(new Vector3d(4, FULL, 0), distance, 0).x, 0.35);
        }
    }

    private static Vector3d fly(Vector3d velocity, double distance, double rise) {
        Vector3d place = new Vector3d();
        for (int tick = 0; tick < 60 && (velocity.y > 0 || place.y > rise); tick++) {
            Vector3d change = Flight.steer(velocity, distance - place.x, 0, 0, rise - place.y, 5.5);
            velocity.x = velocity.x * 0.92 + change.x;
            velocity.y -= Flight.GRAVITY * TICK;
            place.fma(TICK, velocity);
        }
        return distance > 5 ? new Vector3d(velocity) : place;
    }

    @Test
    void runsPastTheNextCellWhenThePathGoesStraightOn() {
        Vector3d change = Flight.steer(new Vector3d(5.5, 6, 0), 1, 0, 5, 0, 5.5);
        assertTrue(5.5 * 0.92 + change.x > 5.4);
    }

    @Test
    void feelsTheGroundOnlyOnTheWayDown() {
        assertTrue(Glider.lands(0.04, -0.5));
        assertTrue(Glider.lands(0.6, -10));
        assertFalse(Glider.lands(0.1, 9));
        assertFalse(Glider.lands(1.5, -10));
    }

    @Test
    void takesTwoStepsInOneJump() {
        List<PathFinder.Step> stairs = List.of(new PathFinder.Step(1, 65, 0), new PathFinder.Step(2, 66, 0),
            new PathFinder.Step(3, 66, 0));
        assertEquals(66, Flight.crest(stairs, 0, 3));
        assertEquals(65, Flight.crest(stairs, 0, 1));
        assertEquals(66, Flight.crest(stairs, 1, 3));
    }

    @Test
    void jumpsEarlierWhenItRunsFaster() {
        Terrain ledge = (x, y, z) -> y < (x < 5 ? 64 : 65) ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;
        List<PathFinder.Step> path = List.of(new PathFinder.Step(4, 64, 0), new PathFinder.Step(5, 65, 0));
        Vector3d place = new Vector3d(3.4, 64, 0.5);
        assertEquals(0, Flight.hurdle(ledge, path, 0, 2, place, 2));
        assertEquals(1, Flight.hurdle(ledge, path, 0, 2, place, 7));
        assertEquals(0, Flight.hurdle(ledge, path, 0, 1, place, 7));
    }
}
