package fr.catanna.autoplay.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class TetherTest {
    private static final Terrain PLAIN = (x, y, z) -> y < 64 ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;
    private static final PathFinder.Step FAR = new PathFinder.Step(1000, PathFinder.ANY_HEIGHT, 0);

    private final Route route = new PathFinder(PLAIN).route(new PathFinder.Step(0, 64, 0), new PathFinder.Step(100, 64, 0)).partial();
    private final Tether tether = new Tether();

    @Test
    void picksTheRouteUpAgainWhereTheBotWasPushedOff() {
        tether.keep(route, 20);
        Tether.Rejoin rejoin = tether.take(new Vector3d(40.5, 64, 9.5), FAR);
        assertTrue(rejoin.goal().x() >= 40 && rejoin.goal().x() < 60);
        assertEquals(route.end(), rejoin.tail().end());
        assertNull(tether.take(new Vector3d(40.5, 64, 9.5), FAR));
    }

    @Test
    void forgetsARouteThatLeadsElsewhere() {
        tether.keep(route, 20);
        assertNull(tether.take(new Vector3d(40.5, 64, 0.5), new PathFinder.Step(-500, PathFinder.ANY_HEIGHT, 0)));
        tether.keep(route, 20);
        assertNull(tether.take(new Vector3d(40.5, 64, 200), FAR));
    }

    @Test
    void theTailKeepsItsOwnCosts() {
        Route tail = route.tail(50);
        assertEquals(route.size() - 50, tail.size());
        assertEquals(route.remaining(50), tail.remaining(0), 1e-9);
        assertFalse(tail.complete());
    }

    @Test
    void aNewGoalOnTheSameLineProlongsTheRoute() {
        PathFinder.Step here = new PathFinder.Step(10, 64, 0);
        assertTrue(Tether.passes(here, route, FAR));
        assertFalse(Tether.passes(here, route, new PathFinder.Step(60, 64, 0)));
    }

    @Test
    void aVoyageAimsFarOnAStraightLineAndNearInABend() {
        List<Itinerary.Waypoint> line = List.of(new Itinerary.Waypoint(64, 0), new Itinerary.Waypoint(128, 0),
            new Itinerary.Waypoint(192, 0), new Itinerary.Waypoint(256, 0), new Itinerary.Waypoint(320, 0),
            new Itinerary.Waypoint(384, 0));
        assertEquals(4, Itinerary.stretch(line, 0, 0, 0));
        List<Itinerary.Waypoint> bend = List.of(new Itinerary.Waypoint(64, 0), new Itinerary.Waypoint(128, 0),
            new Itinerary.Waypoint(192, 0), new Itinerary.Waypoint(192, 64), new Itinerary.Waypoint(192, 128),
            new Itinerary.Waypoint(192, 192));
        assertTrue(Itinerary.stretch(bend, 0, 0, 0) < 4);
    }
}
