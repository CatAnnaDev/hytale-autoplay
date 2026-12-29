package fr.catanna.autoplay.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.world.Terrain;
import fr.catanna.autoplay.world.Terrain.Cell;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ToilTest {
    private static final PathFinder.Step START = new PathFinder.Step(0, 64, 0);

    private record Rock(double effort, int bricks) implements Works {
        @Override
        public double effort(int x, int y, int z) {
            return effort;
        }
    }

    private static Cell ground(int y) {
        return y < 64 ? Cell.SOLID : Cell.OPEN;
    }

    private static final class Yard implements Terrain {
        private final Terrain base;
        private final Set<PathFinder.Step> dug = new HashSet<>();
        private final Set<PathFinder.Step> laid = new HashSet<>();

        Yard(Terrain base) {
            this.base = base;
        }

        @Override
        public Cell at(int x, int y, int z) {
            PathFinder.Step cell = new PathFinder.Step(x, y, z);
            return laid.contains(cell) ? Cell.SOLID : dug.contains(cell) ? Cell.OPEN : base.at(x, y, z);
        }

        void build(Route route) {
            for (int index = 0; index < route.size(); index++) {
                Passage passage = Passage.inspect(this, route.before(index), route.steps().get(index));
                for (int turn = 0; passage != Passage.FREE; turn++) {
                    assertTrue(turn < 5 && passage.kind() != Passage.Kind.BROKEN,
                        passage + " at " + index + " of " + route.steps());
                    PathFinder.Step cell =
                        new PathFinder.Step(passage.cell().x, passage.cell().y, passage.cell().z);
                    (passage.kind() == Passage.Kind.DIG ? dug : laid).add(cell);
                    passage = Passage.inspect(this, route.before(index), route.steps().get(index));
                }
            }
        }
    }

    private static Yard complete(Terrain terrain, Works works, PathFinder.Step goal) {
        long started = System.nanoTime();
        Route route = new PathFinder(terrain, works).route(START, goal);
        System.out.println("works " + route.size() + " steps in " + (System.nanoTime() - started) / 1_000_000 + " ms");
        assertTrue(route.complete(), route.steps().toString());
        Yard yard = new Yard(terrain);
        yard.build(route);
        assertTrue(yard.laid.size() <= works.bricks());
        return yard;
    }

    @Test
    void walksAroundASmallWallRatherThanDigging() {
        Yard yard = complete((x, y, z) -> x == 5 && Math.abs(z) < 4 && y < 72 ? Cell.SOLID : ground(y),
            new Rock(6, 20), new PathFinder.Step(10, 64, 0));
        assertTrue(yard.dug.isEmpty() && yard.laid.isEmpty());
    }

    @Test
    void digsThroughAnEndlessWall() {
        Yard yard = complete((x, y, z) -> x == 5 && y < 90 ? Cell.SOLID : ground(y),
            new Rock(6, 0), new PathFinder.Step(20, 64, 0));
        assertEquals(2, yard.dug.size());
    }

    @Test
    void bridgesAnEndlessRavine() {
        Yard yard = complete((x, y, z) -> x > 2 && x < 9 ? Cell.OPEN : ground(y),
            new Rock(6, 8), new PathFinder.Step(20, 64, 0));
        assertTrue(yard.laid.size() >= 4 && yard.laid.size() <= 6);
    }

    @Test
    void refusesABridgeItCannotFinish() {
        assertFalse(new PathFinder((x, y, z) -> x > 2 && x < 30 ? Cell.OPEN : ground(y), new Rock(6, 5))
            .route(START, new PathFinder.Step(40, 64, 0)).complete());
    }

    @Test
    void climbsOutOfADeepHole() {
        Yard yard = complete((x, y, z) -> y < 64 || y < 76 && Math.max(Math.abs(x), Math.abs(z)) > 1
            ? Cell.SOLID : Cell.OPEN, new Rock(6, 30), new PathFinder.Step(-40, 76, 0));
        assertTrue(yard.laid.size() >= 6);
        assertTrue(yard.dug.size() <= 6, yard.dug.toString());
    }

    @Test
    void stairsDownToAGoalUnderground() {
        complete((x, y, z) -> ground(y), new Rock(6, 0), new PathFinder.Step(8, 34, 5));
    }

    @Test
    void neverDigsWhereItIsForbidden() {
        assertFalse(new PathFinder((x, y, z) -> x == 5 ? Cell.SOLID : ground(y), new Rock(Works.IMPOSSIBLE, 0))
            .route(START, new PathFinder.Step(20, 64, 0)).complete());
    }

    @Test
    void neverOpensAWallHoldingBackWater() {
        Terrain dam = (x, y, z) -> x == 5 && y < 90 ? Cell.SOLID : x > 5 && y > 63 && y < 90 ? Cell.WATER : ground(y);
        assertFalse(new PathFinder(dam, new Rock(6, 0)).route(START, new PathFinder.Step(20, 64, 0)).complete());
    }

    @Test
    void splicedRoutesKeepTheirCosts() {
        Terrain flat = (x, y, z) -> ground(y);
        Route route = new PathFinder(flat).route(START, new PathFinder.Step(20, 64, 0));
        Route tail = new PathFinder(flat).route(route.before(8), new PathFinder.Step(20, 64, 0));
        Route joined = route.splice(8, tail);
        assertEquals(route.size(), joined.size());
        assertEquals(route.remaining(0), joined.remaining(0), 1e-9);
        assertEquals(route.remaining(8), joined.remaining(8), 1e-9);
    }
}
