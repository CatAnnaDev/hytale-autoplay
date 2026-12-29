package fr.catanna.autoplay.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import fr.catanna.autoplay.world.Terrain;
import fr.catanna.autoplay.world.Terrain.Cell;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import org.junit.jupiter.api.Test;

class OutletTest {
    private static final PathFinder.Step START = new PathFinder.Step(0, 0, 0);

    private static PathFinder.Step out(Terrain terrain) {
        return Outlet.next(terrain, START, cell -> Outlet.harmless(terrain, cell));
    }

    private static PathFinder.Step up(Terrain terrain) {
        return Outlet.next(terrain, START, cell -> Outlet.breathes(terrain, cell));
    }

    @Test
    void leavesTheLavaByTheNearestBank() {
        assertEquals(new PathFinder.Step(1, 0, 0), out((x, y, z) -> y < 0 ? Cell.SOLID
            : y == 0 && x >= -6 && x <= 1 && Math.abs(z) < 9 ? Cell.DANGER : Cell.OPEN));
    }

    @Test
    void climbsOutOfALavaPit() {
        assertEquals(new PathFinder.Step(0, 1, 0), out((x, y, z) -> y < 0 ? Cell.SOLID
            : y > 0 ? Cell.OPEN : x == 0 && z == 0 ? Cell.DANGER : Cell.SOLID));
    }

    @Test
    void swimsStraightUpInOpenWater() {
        assertEquals(new PathFinder.Step(0, 1, 0), up((x, y, z) -> y < 0 ? Cell.SOLID : y < 8 ? Cell.WATER : Cell.OPEN));
    }

    @Test
    void divesAroundAnOverhang() {
        Terrain cave = (x, y, z) -> y < -3 ? Cell.SOLID : y == 2 && x < 4 ? Cell.SOLID
            : x == 1 && y > -2 && y < 2 ? Cell.SOLID : y < 6 ? Cell.WATER : Cell.OPEN;
        assertEquals(new PathFinder.Step(0, -1, 0), up((x, y, z) -> Math.abs(z) > 0 || x < 0 ? Cell.SOLID : cave.at(x, y, z)));
    }

    @Test
    void admitsWhenThereIsNoWayOut() {
        assertNull(up((x, y, z) -> x == 0 && z == 0 && y >= 0 && y < 2 ? Cell.WATER : Cell.SOLID));
    }

    @Test
    void feelsTheLavaThatOnlyTouchesItsShoulder() {
        Terrain pool = (x, y, z) -> y < 0 ? Cell.SOLID : x >= 1 ? Cell.DANGER : Cell.OPEN;
        assertTrue(Outlet.scorched(pool, 0.7, 0.1, 0.5));
        assertFalse(Outlet.scorched(pool, 0.5, 0.1, 0.5));
    }

    @Test
    void keepsItsDistanceFromFlowingLava() {
        Terrain pool = (x, y, z) -> y < 0 ? Cell.SOLID : y == 0 && x <= -2 ? Cell.DANGER : Cell.OPEN;
        assertFalse(Outlet.clearOf(pool, START, 4));
        assertTrue(Outlet.clearOf(pool, new PathFinder.Step(3, 0, 0), 4));
        assertEquals(new PathFinder.Step(1, 0, 0), Outlet.next(pool, START,
            cell -> Outlet.harmless(pool, cell) && Outlet.clearOf(pool, cell, 4)));
    }
}
