package fr.catanna.autoplay.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class WalkerTest {
    private final Terrain terrain = (x, y, z) -> y < 64 ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;
    private final Walker walker = new Walker(terrain);
    private final Explorer explorer = new Explorer();

    @Test
    void centersInTheCellItStandsIn() {
        Vector3d corner = new Vector3d(0.05, 64, 0.05);
        assertTrue(walker.planNearest(corner, step -> true));
        assertTrue(walker.arrived());
        walker.center(corner);
        Motion motion = walker.step(0.03f, corner, 5, explorer);
        assertNotNull(motion);
        assertEquals(0.45, motion.dx(), 1e-9);
        assertNull(walker.step(0.03f, new Vector3d(0.5, 64, 0.5), 5, explorer));
    }

    @Test
    void arrivesOnlyOnceLanded() {
        walker.center(new Vector3d(0.5, 64, 0.5));
        assertNotNull(walker.step(0.03f, new Vector3d(0.5, 65, 0.5), 5, explorer));
        assertFalse(walker.arrived());
        assertNull(walker.step(0.03f, new Vector3d(0.5, 64.1, 0.5), 5, explorer));
        assertTrue(walker.arrived());
    }

    @Test
    void walksAcrossOpenGroundWithoutLosingItsRoute() {
        PathFinder finder = new PathFinder(terrain);
        for (int turn = 0; turn <= 60; turn += 5) {
            walker.follow(finder.route(new PathFinder.Step(0, 64, 0), new PathFinder.Step(60, 64, turn)));
            Vector3d position = new Vector3d(0.5, 64, 0.5);
            int ticks = 0;
            for (Motion motion = walker.step(0.033f, position, 5, explorer); motion != null;
                 motion = walker.step(0.033f, position, 5, explorer)) {
                double length = Math.max(1e-6, Math.hypot(motion.dx(), motion.dz()));
                double stride = Math.min(length, 0.2 * motion.pace());
                position.add(motion.dx() / length * stride, 0, motion.dz() / length * stride);
                assertFalse(walker.stuck() || walker.strayed(position), "lost at " + position + " towards " + turn);
                assertTrue(++ticks < 700, "too slow towards " + turn);
            }
        }
    }

    @Test
    void aLateHeightNeverTurnsAStepIntoAJump() {
        Terrain flight = new Terrain() {
            @Override
            public Cell at(int x, int y, int z) {
                return y < 64 + Math.max(0, x) ? Cell.SOLID : Cell.OPEN;
            }

            @Override
            public boolean strolls(double feet, int x, int y, int z, double dx, double dz) {
                return y - feet <= 1;
            }
        };
        Walker climber = new Walker(flight);
        climber.follow(List.of(new PathFinder.Step(2, 66, 0), new PathFinder.Step(3, 67, 0)));
        assertFalse(climber.step(0.03f, new Vector3d(1.5, 64.5, 0.5), 5, explorer).jump());
    }

    @Test
    void jumpsOntoTheBlockItKeepsPushing() {
        Walker climber = new Walker((x, y, z) -> y < (x < 1 ? 64 : 65) ? Terrain.Cell.SOLID : Terrain.Cell.OPEN);
        climber.follow(List.of(new PathFinder.Step(3, 65, 0), new PathFinder.Step(4, 65, 0)));
        Vector3d foot = new Vector3d(0.7, 64, 0.5);
        climber.step(0.3f, foot, 0, explorer);
        assertTrue(climber.step(0.3f, foot, 0, explorer).jump());
        assertEquals(0, climber.index());
    }

    @Test
    void grabsTheBankWhenItStandsOnTheBottomOfTheWater() {
        Walker wader = new Walker((x, y, z) -> y < (x < 1 ? 64 : 66) ? Terrain.Cell.SOLID
            : x < 1 && y < 66 ? Terrain.Cell.WATER : Terrain.Cell.OPEN);
        wader.follow(List.of(new PathFinder.Step(0, 65, 0), new PathFinder.Step(1, 66, 0), new PathFinder.Step(2, 66, 0)));
        Vector3d bottom = new Vector3d(0.67, 64, 0.5);
        Motion motion = wader.step(0.03f, bottom, 0, explorer);
        assertEquals(1, wader.index());
        assertTrue(motion.jump() && motion.climbs());
        assertEquals(66, motion.ledge(), 1e-9);
    }
}
