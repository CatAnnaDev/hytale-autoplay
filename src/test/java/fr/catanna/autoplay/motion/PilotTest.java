package fr.catanna.autoplay.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.protocol.FluidFXMovementSettings;
import fr.catanna.autoplay.world.Chart;
import fr.catanna.autoplay.world.Chart.Ground;
import fr.catanna.autoplay.world.Cover;
import fr.catanna.autoplay.world.Footpaths;
import fr.catanna.autoplay.world.Geography;
import fr.catanna.autoplay.world.Terrain;
import fr.catanna.autoplay.world.Terrain.Cell;
import java.util.Arrays;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;

class PilotTest {
    private static final int GRASS = 100;
    private static final Terrain CAVE = (x, y, z) ->
        y >= GRASS || y >= 60 && y < 63 && Math.abs(z) <= 1 && x >= 0 && x <= 60
            || x > 60 && x <= 100 && Math.abs(z) <= 1 && y >= x && y < x + 3 ? Cell.OPEN : Cell.SOLID;
    private static final Terrain SEALED = (x, y, z) ->
        y >= GRASS || y >= 60 && y < 63 && Math.abs(z) <= 1 && x >= 0 && x <= 20 ? Cell.OPEN : Cell.SOLID;
    private static final PathFinder.Step BOTTOM = new PathFinder.Step(5, 60, 0);
    private static final PathFinder.Step WEST = new PathFinder.Step(-400, PathFinder.ANY_HEIGHT, 0);

    private final Geography map = Geography.fleeting();
    private final Pilot pilot = new Pilot(map);

    private static void paint(Chart chart, int fromX, int toX, int fromZ, int toZ, Ground ground) {
        short[] tiles = new short[Chart.SIDE * Chart.SIDE];
        Arrays.fill(tiles, Chart.tile(ground, GRASS));
        for (int x = fromX; x < toX; x++) {
            for (int z = fromZ; z < toZ; z++) {
                chart.record(x, z, tiles);
            }
        }
    }

    @Test
    void walksOutOfACaveBeforeTravelling() {
        Pilot.Leg leg = pilot.plan(CAVE, BOTTOM, WEST, false);
        assertTrue(leg.staged());
        assertNotNull(leg.ready());
        assertFalse(Cover.buried(CAVE, leg.goal().x(), leg.goal().y(), leg.goal().z()));
        assertTrue(leg.goal().x() > 60);
    }

    @Test
    void climbsStraightUpWhenTheCaveIsClosed() {
        Pilot.Leg leg = pilot.plan(SEALED, BOTTOM, WEST, false);
        assertTrue(leg.staged());
        assertNull(leg.ready());
        assertEquals(GRASS, leg.goal().y());
        assertTrue(Math.hypot(leg.goal().x() - BOTTOM.x(), leg.goal().z()) < 45);
    }

    @Test
    void followsTheWayItCameIn() {
        for (int x = 110; x >= 5; x--) {
            int height = x > 100 ? GRASS : Math.max(60, x);
            map.paths().tread(new Vector3d(x + 0.5, height, 0.5), () -> height > 92);
        }
        Pilot.Leg leg = pilot.plan(CAVE, BOTTOM, WEST, false);
        assertTrue(leg.staged());
        assertNull(leg.ready());
        assertTrue(leg.goal().x() > BOTTOM.x() + 20);
    }

    @Test
    void goesStraightToANearbyGoal() {
        PathFinder.Step near = new PathFinder.Step(20, 60, 0);
        Pilot.Leg leg = pilot.plan(CAVE, BOTTOM, near, false);
        assertFalse(leg.staged());
        assertEquals(near, leg.goal());
    }

    @Test
    void cutsALongTripIntoStages() {
        Pilot.Leg leg = pilot.plan((x, y, z) -> y < GRASS ? Cell.SOLID : Cell.OPEN,
            new PathFinder.Step(0, GRASS, 0), WEST, false);
        assertTrue(leg.staged());
        assertTrue(leg.goal().x() < -60 && leg.goal().x() > -130);
        assertTrue(leg.gap(new PathFinder.Step(0, GRASS, 0)) > leg.gap(leg.goal()));
    }

    @Test
    void goesAroundKnownLava() {
        Chart chart = map.chart();
        paint(chart, -2, 10, -6, 6, Ground.LAND);
        paint(chart, 3, 5, -2, 3, Ground.LAVA);
        Course.Way way = Course.plot(chart, 0, 16, 280, 16);
        for (int step = 0; step < way.xs().length; step++) {
            assertFalse(Chart.ground(chart.at(way.xs()[step], way.zs()[step])) == Ground.LAVA);
        }
    }

    @Test
    void goesAroundADeadEndItAlreadyMet() {
        Chart chart = map.chart();
        paint(chart, 0, 4, 0, 1, Ground.LAND);
        for (int x = 60; x < 68; x += 4) {
            for (int z = 0; z < 24; z += 4) {
                chart.scar(x, z);
            }
        }
        Course.Way way = Course.plot(chart, 2, 10, 120, 10);
        for (int step = 0; step < way.xs().length; step++) {
            assertEquals(0, Chart.scars(chart.at(way.xs()[step], way.zs()[step])));
        }
    }

    @Test
    void refusesATrailLongerThanItsLimit() {
        Footpaths paths = map.paths();
        for (int x = 0; x <= 90; x++) {
            paths.tread(new Vector3d(x + 0.5, 64, 0.5), () -> false);
        }
        Vector3d from = new Vector3d(0.5, 64, 0.5);
        Vector3d to = new Vector3d(90.5, 64, 0.5);
        assertEquals(90, Trek.between(paths, from, to, 200).length(), 1);
        assertNull(Trek.between(paths, from, to, 50));
        assertNull(Trek.outside(paths, from, 200));
    }

    @Test
    void swimsAtTheSpeedsOfTheGame() {
        FluidFXMovementSettings water = new FluidFXMovementSettings();
        water.swimUpSpeed = 2.5f;
        water.swimDownSpeed = -2.5f;
        assertEquals(2.5, Buoyancy.lift(8, water), 1e-6);
        assertEquals(-2.5, Buoyancy.lift(-8, water), 1e-6);
        assertEquals(0, Buoyancy.lift(0, water), 1e-6);
        assertEquals(2.5, Buoyancy.lift(Buoyancy.UNGUIDED, water), 1e-6);
    }

    @Test
    void crossesALakeAndClimbsOut() {
        Terrain lake = (x, y, z) -> y < 50 ? Cell.SOLID : x > 5 && x < 40 ? y < 64 ? Cell.WATER : Cell.OPEN
            : y < 64 ? Cell.SOLID : Cell.OPEN;
        assertEquals(63, Buoyancy.surface(lake, 20, 55, 0));
        List<PathFinder.Step> path = new PathFinder(lake).towards(0, 64, 0, 45, 0);
        assertTrue(path.getLast().x() >= 44);
        assertTrue(path.stream().noneMatch(step -> step.x() > 6 && step.x() < 39 && step.y() < 63));
    }

    @Test
    void takesAPadOnlyWhenItSavesDistance() {
        Crossing pads = new Crossing(new Vector3i(10, 64, 0), new Vector3i(900, 64, 0));
        Vector3d here = new Vector3d(0.5, 64, 0.5);
        assertEquals(pads, Crossing.best(List.of(pads), here, 1000, 0));
        assertNull(Crossing.best(List.of(pads), here, 300, 0));
        assertNull(Crossing.best(List.of(), here, 1000, 0));
    }

    @Test
    void divesOnlyIntoDeepWater() {
        assertTrue(new PathFinder(ledge(3)).towards(0, 74, 0, 20, 0).getLast().x() >= 19);
        assertTrue(new PathFinder(ledge(1)).towards(0, 74, 0, 20, 0).getLast().x() < 6);
    }

    private static Terrain ledge(int depth) {
        return (x, y, z) -> x <= 5 ? y < 74 ? Cell.SOLID : Cell.OPEN
            : y < 64 - depth ? Cell.SOLID : y < 64 ? Cell.WATER : Cell.OPEN;
    }
}
