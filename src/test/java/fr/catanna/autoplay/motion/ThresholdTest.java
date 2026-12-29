package fr.catanna.autoplay.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import org.junit.jupiter.api.Test;

class ThresholdTest {
    private static final class House implements Terrain {
        @Override
        public Cell at(int x, int y, int z) {
            return y < 64 || z == 0 && x != 0 && y < 67 ? Cell.SOLID : Cell.OPEN;
        }

        @Override
        public boolean tight(int x, int y, int z) {
            return x == 0 && Math.abs(z) <= 1 || z == 0 && Math.abs(x) == 1;
        }
    }

    private final House house = new House();

    @Test
    void doorsAreFacedBeforeTheyAreCrossed() {
        List<PathFinder.Step> steps = new PathFinder(house).towards(-3, 64, 3, new PathFinder.Step(3, 64, -4));
        assertTrue(steps.containsAll(List.of(new PathFinder.Step(0, 64, 1), new PathFinder.Step(0, 64, 0),
            new PathFinder.Step(0, 64, -1))), steps::toString);
        PathFinder.Step before = new PathFinder.Step(-3, 64, 3);
        for (PathFinder.Step step : steps) {
            if (house.tight(step.x(), step.y(), step.z()) || house.tight(before.x(), before.y(), before.z())) {
                assertEquals(1, Math.abs(step.x() - before.x()) + Math.abs(step.z() - before.z()), steps::toString);
            }
            before = step;
        }
    }

    @Test
    void aDoorIsOnlyCutThroughWhenCentred() {
        List<PathFinder.Step> across = List.of(new PathFinder.Step(0, 64, 1), new PathFinder.Step(0, 64, 0),
            new PathFinder.Step(0, 64, -1), new PathFinder.Step(0, 64, -2));
        assertEquals(3, new Shortcut(house).farthest(0.5, 64, 2.5, across, 0));
        assertEquals(0, new Shortcut(house).farthest(0.85, 64, 2.5, across, 0));
    }

    @Test
    void patienceRunsOutInsteadOfBlocking() {
        PathFinder.Step door = new PathFinder.Step(0, 64, 0);
        assertEquals(0.2, Threshold.reach(house, door, 0));
        assertEquals(0.6, Threshold.reach(house, door, 2));
    }
}
