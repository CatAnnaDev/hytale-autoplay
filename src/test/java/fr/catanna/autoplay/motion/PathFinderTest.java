package fr.catanna.autoplay.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.world.Terrain;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class PathFinderTest {
    private final Map<List<Integer>, Terrain.Cell> edits = new HashMap<>();
    private final Terrain terrain = (x, y, z) ->
        edits.getOrDefault(List.of(x, y, z), y < 64 ? Terrain.Cell.SOLID : Terrain.Cell.OPEN);

    private void wall(int x, int fromZ, int toZ, int height, Terrain.Cell cell) {
        for (int z = fromZ; z <= toZ; z++) {
            for (int y = 64; y < 64 + height; y++) {
                edits.put(List.of(x, y, z), cell);
            }
        }
    }

    private PathFinder.Step last(List<PathFinder.Step> path) {
        return path.get(path.size() - 1);
    }

    @Test
    void reachesTargetOnFlatGround() {
        List<PathFinder.Step> path = new PathFinder(terrain).towards(0, 64, 0, 40, 0);
        assertTrue(Math.abs(last(path).x() - 40) <= 1 && Math.abs(last(path).z()) <= 1);
        assertTrue(path.size() <= 40);
    }

    @Test
    void walksAroundWall() {
        wall(5, -6, 6, 5, Terrain.Cell.SOLID);
        List<PathFinder.Step> path = new PathFinder(terrain).towards(0, 64, 0, 10, 0);
        assertTrue(last(path).x() >= 9);
        assertTrue(path.stream().noneMatch(s -> s.x() == 5 && Math.abs(s.z()) <= 6));
    }

    @Test
    void jumpsSingleBlock() {
        wall(5, -200, 200, 1, Terrain.Cell.SOLID);
        List<PathFinder.Step> path = new PathFinder(terrain).towards(0, 64, 0, 10, 0);
        assertTrue(path.contains(new PathFinder.Step(5, 65, 0)));
        assertTrue(Math.abs(last(path).x() - 10) <= 1 && Math.abs(last(path).z()) <= 1);
    }

    @Test
    void refusesDanger() {
        wall(5, -200, 200, 1, Terrain.Cell.DANGER);
        List<PathFinder.Step> path = new PathFinder(terrain).towards(0, 64, 0, 10, 0);
        assertTrue(path.stream().allMatch(s -> s.x() != 5 || Math.abs(s.z()) > 100));
    }

    @Test
    void jumpsDownWhereTheGameDoesNoHarm() {
        Terrain cliff = drop(Strides.HARMLESS_DROP);
        assertTrue(new PathFinder(cliff).route(new PathFinder.Step(0, 64, 0),
            new PathFinder.Step(10, 64 - Strides.HARMLESS_DROP, 0)).complete());
        assertTrue(new PathFinder(drop(Strides.ROLLED_DROP)).route(new PathFinder.Step(0, 64, 0),
            new PathFinder.Step(10, 64 - Strides.ROLLED_DROP, 0)).complete());
        assertFalse(new PathFinder(drop(Strides.ROLLED_DROP + 1)).route(new PathFinder.Step(0, 64, 0),
            new PathFinder.Step(10, 63 - Strides.ROLLED_DROP, 0)).complete());
        assertTrue(Math.sqrt(2 * Flight.GRAVITY * Strides.HARMLESS_DROP) < 21);
        assertTrue(Math.sqrt(2 * Flight.GRAVITY * Strides.ROLLED_DROP) < 25);
    }

    @Test
    void goesOnFromWhereItLandedInsteadOfTurningBack() {
        Shortcut shortcut = new Shortcut(terrain);
        List<PathFinder.Step> path = new PathFinder(terrain).towards(0, 64, 0, 30, 0);
        int onward = shortcut.onward(new Vector3d(8.5, 64, 3.5), path, 1, path.size());
        assertTrue(path.get(onward).x() > 12);
        assertEquals(1, shortcut.onward(new Vector3d(8.5, 58, 3.5), path, 1, path.size()));
        assertTrue(shortcut.onward(new Vector3d(8.5, 64, 3.5), path, 1, 10) < 10);
    }

    @Test
    void staysOnItsWayWhileItCutsBackToTheRoute() {
        Vector3d hop = new Vector3d(0.5, 64, 0.5);
        PathFinder.Step aim = new PathFinder.Step(10, 64, 0);
        assertEquals(0, Shortcut.aside(new Vector3d(5.5, 64, 0.5), hop, aim), 1e-9);
        assertEquals(4, Shortcut.aside(new Vector3d(5.5, 64, 4.5), hop, aim), 1e-9);
        assertEquals(Double.POSITIVE_INFINITY, Shortcut.aside(hop, null, aim));
    }

    private static Terrain drop(int depth) {
        return (x, y, z) -> y < (x < 5 ? 64 : 64 - depth) ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;
    }

    @Test
    void refusesDeepDrop() {
        for (int z = -100; z <= 100; z++) {
            for (int x = 5; x <= 7; x++) {
                for (int y = 50; y < 64; y++) {
                    edits.put(List.of(x, y, z), Terrain.Cell.OPEN);
                }
            }
        }
        List<PathFinder.Step> path = new PathFinder(terrain).towards(0, 64, 0, 10, 0);
        assertTrue(path.stream().allMatch(s -> s.x() != 5 || Math.abs(s.z()) > 100));
    }

    @Test
    void aimsStraightAcrossOpenGround() {
        PathFinder finder = new PathFinder(terrain);
        List<PathFinder.Step> path = finder.towards(0, 64, 0, 20, 7);
        assertTrue(new Shortcut(terrain).farthest(0.5, path.getFirst().y(), 0.5, path, 0) >= Shortcut.LOOKAHEAD - 1);
    }

    @Test
    void neverAimsThroughCorners() {
        wall(3, -4, 4, 2, Terrain.Cell.SOLID);
        PathFinder finder = new PathFinder(terrain);
        List<PathFinder.Step> path = finder.towards(2, 64, 0, 6, 0);
        for (int from = 0; from < path.size(); from++) {
            PathFinder.Step origin = from == 0 ? new PathFinder.Step(2, 64, 0) : path.get(from - 1);
            PathFinder.Step aim = path.get(new Shortcut(terrain).farthest(origin.x() + 0.5, origin.y(), origin.z() + 0.5, path, from));
            boolean crosses = (origin.x() - 3) * (aim.x() - 3) < 0 && Math.abs(origin.z()) <= 4 && Math.abs(aim.z()) <= 4;
            assertFalse(crosses);
        }
    }

    @Test
    void explorerLeavesBlockedDirection() {
        Explorer explorer = new Explorer();
        Explorer.Target first = explorer.next(0, 0);
        explorer.blocked(first);
        assertFalse(first.equals(explorer.next(0, 0)));
    }

    @Test
    void walksThroughDoors() {
        wall(5, -200, 200, 3, Terrain.Cell.SOLID);
        edits.put(List.of(5, 64, 2), Terrain.Cell.DOOR);
        edits.put(List.of(5, 65, 2), Terrain.Cell.DOOR);
        List<PathFinder.Step> path = new PathFinder(terrain).towards(0, 64, 0, 10, 0);
        assertTrue(path.contains(new PathFinder.Step(5, 64, 2)));
        assertTrue(Math.abs(last(path).x() - 10) <= 1 && Math.abs(last(path).z()) <= 1);
    }

    @Test
    void nearestIgnoresWhatIsSealedOff() {
        wall(3, -200, 200, 3, Terrain.Cell.SOLID);
        List<PathFinder.Step> path = new PathFinder(terrain).nearest(0, 64, 0,
            step -> step.x() == 4 || step.x() == -9);
        assertEquals(-9, last(path).x());
    }

    @Test
    void wallsHideBlocks() {
        wall(3, -5, 5, 3, Terrain.Cell.SOLID);
        assertFalse(terrain.visible(0.5, 65.6, 0.5, 5, 65, 0));
        assertTrue(terrain.visible(0.5, 65.6, 0.5, 3, 65, 0));
    }

    @Test
    void aFaceIsEnoughToHitABlock() {
        edits.put(List.of(4, 65, 0), Terrain.Cell.SOLID);
        edits.put(List.of(5, 65, 0), Terrain.Cell.SOLID);
        assertFalse(terrain.visible(0.5, 68, 0.5, 5, 65, 0));
        assertTrue(terrain.glimpsed(0.5, 68, 0.5, 5, 65, 0));
        assertFalse(terrain.glimpsed(0.5, 65.6, 0.5, 5, 65, 0));
    }

    @Test
    void leapsOverSingleGaps() {
        for (int z = -200; z <= 200; z++) {
            for (int y = 40; y < 64; y++) {
                edits.put(List.of(5, y, z), Terrain.Cell.OPEN);
            }
        }
        List<PathFinder.Step> path = new PathFinder(terrain).towards(0, 64, 0, 12, 0);
        assertTrue(last(path).x() >= 11);
        assertTrue(path.stream().noneMatch(step -> step.x() == 5));
    }

    @Test
    void neverClimbsFences() {
        wall(5, -200, 200, 1, Terrain.Cell.TALL);
        assertTrue(new PathFinder(terrain).towards(0, 64, 0, 10, 0).stream().allMatch(step -> step.x() != 5 || Math.abs(step.z()) > 100));
    }

    @Test
    void crossesALongMazeQuickly() {
        Terrain maze = (x, y, z) -> y < 64 || y < 67 && Math.floorMod(x, 10) == 5
            && Math.floorMod(z + (Math.floorMod(x, 20) == 5 ? 0 : 30), 60) != 0 ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;
        long start = System.nanoTime();
        List<PathFinder.Step> path = new PathFinder(maze).towards(0, 64, 0, 150, 0);
        long millis = (System.nanoTime() - start) / 1_000_000;
        System.out.println("maze " + path.size() + " steps in " + millis + " ms");
        assertTrue(last(path).x() >= 149);
        assertTrue(millis < 1500);
    }

    @Test
    void hoistsItselfOntoLedgesUpToFourBlocks() {
        for (int height = 2; height <= 4; height++) {
            edits.clear();
            wall(5, -200, 200, height, Terrain.Cell.SOLID);
            PathFinder.Step last = new PathFinder(terrain).towards(0, 64, 0, 5, 0).getLast();
            assertEquals(64 + height, new PathFinder(terrain).nearest(0, 64, 0, step -> step.x() == 5).getLast().y());
            assertTrue(last.x() >= 4);
        }
    }

    @Test
    void cannotHoistItselfHigherOrUnderACeiling() {
        wall(5, -200, 200, 5, Terrain.Cell.SOLID);
        assertNull(new PathFinder(terrain).nearest(0, 64, 0, step -> step.x() == 5));
    }

    @Test
    void prefersStairsToAJump() {
        wall(5, -200, 200, 1, Terrain.Cell.SOLID);
        Terrain stairs = new Terrain() {
            @Override
            public Cell at(int x, int y, int z) {
                return terrain.at(x, y, z);
            }

            @Override
            public boolean ramp(int fromX, int fromY, int fromZ, int x, int y, int z) {
                return z == 1;
            }
        };
        assertTrue(new PathFinder(stairs).towards(0, 64, 0, 10, 0).contains(new PathFinder.Step(5, 65, 1)));
    }
}
