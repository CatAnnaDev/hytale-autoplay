package fr.catanna.autoplay.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;

class TunnelTest {
    private static final PathFinder.Step START = new PathFinder.Step(0, 64, 0);
    private static final Tunnel.Rock STONE = (x, y, z) -> 2;
    private static final Terrain GROUND = (x, y, z) -> y < 64 ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;

    @Test
    void digsStairsDownToBuriedOre() {
        Vector3i ore = new Vector3i(6, 55, 3);
        List<PathFinder.Step> steps = new Tunnel(GROUND, STONE, 0).dig(START, ore);
        assertNotNull(steps);
        PathFinder.Step before = START;
        for (PathFinder.Step step : steps) {
            assertTrue(Math.abs(step.y() - before.y()) <= 1);
            assertEquals(1, Math.abs(step.x() - before.x()) + Math.abs(step.z() - before.z()));
            before = step;
        }
        assertTrue(before.y() + 1 == ore.y || before.y() + 2 == ore.y);
    }

    @Test
    void neverUndercutsTheStepsItIsAboutToWalk() {
        List<PathFinder.Step> zigzag = List.of(new PathFinder.Step(1, 63, 0), new PathFinder.Step(0, 62, 0),
            new PathFinder.Step(1, 61, 0));
        assertTrue(Tunnel.openings(zigzag.get(1), zigzag.get(2)).contains(new Vector3i(1, 62, 0)));
        assertTrue(Tunnel.carries(START, zigzag, 0, 2, new Vector3i(1, 62, 0)));
        assertTrue(Tunnel.carries(START, zigzag, 0, 2, new Vector3i(0, 63, 0)));
        assertTrue(!Tunnel.carries(START, zigzag, 0, 2, new Vector3i(1, 61, 0)));
    }

    @Test
    void neverOpensLava() {
        Terrain lava = (x, y, z) -> y < 60 ? Terrain.Cell.DANGER : GROUND.at(x, y, z);
        assertNull(new Tunnel(lava, STONE, 0).dig(START, new Vector3i(4, 59, 0)));
    }

    @Test
    void refusesRockItCannotBreak() {
        assertNull(new Tunnel(GROUND, (x, y, z) -> Double.POSITIVE_INFINITY, 0).dig(START, new Vector3i(4, 55, 0)));
    }

    @Test
    void breaksOutOfAPit() {
        Terrain pit = (x, y, z) -> x == 0 && z == 0 ? y < 64 ? Terrain.Cell.SOLID : Terrain.Cell.OPEN
            : y < 70 ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;
        List<PathFinder.Step> steps = new Tunnel(pit, STONE, 0).leave(START, 5);
        assertNotNull(steps);
        assertTrue(pit.standable(steps.getLast().x(), steps.getLast().y(), steps.getLast().z()));
    }

    @Test
    void stepsIntoTheHollowLeftByTheOre() {
        Vector3i hollow = new Vector3i(1, 65, 0);
        Terrain wall = (x, y, z) -> x < 1 || x == 1 && y == 65 ? GROUND.at(x, y, z) : Terrain.Cell.SOLID;
        List<PathFinder.Step> steps = new Tunnel(wall, STONE, 0).enter(START, hollow);
        assertNotNull(steps);
        assertEquals(1, steps.getLast().x());
        assertTrue(hollow.y - steps.getLast().y() <= 1);
    }

    @Test
    void reachesIronFarBelow() {
        Vector3i ore = new Vector3i(13, 18, -11);
        List<PathFinder.Step> steps = new Tunnel(GROUND, STONE, 0).dig(START, ore);
        assertNotNull(steps);
        assertTrue(steps.size() < 80);
    }

    private static final Tunnel.Rock BEDROCK = (x, y, z) -> Double.POSITIVE_INFINITY;
    private static final Terrain WELL = (x, y, z) -> x == 0 && z == 0 ? y < 64 ? Terrain.Cell.SOLID : Terrain.Cell.OPEN
        : y < 70 ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;

    @Test
    void dropsIntoACaveInsteadOfPavingBelowItsLedge() {
        Terrain cave = (x, y, z) -> y < 61 || y < 64 && x < 1 || y > 66 ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;
        List<PathFinder.Step> steps = new Tunnel(cave, STONE, 10).dig(START, new Vector3i(6, 58, 0));
        assertNotNull(steps);
        assertEquals(new PathFinder.Step(1, 61, 0), steps.getFirst());
        PathFinder.Step before = START;
        for (PathFinder.Step step : steps) {
            Vector3i floor = Tunnel.floor(step);
            assertTrue(cave.at(floor.x, floor.y, floor.z).solid(), "nothing to stand on at " + step + " after " + before);
            before = step;
        }
    }

    @Test
    void stacksBlocksUnderItselfToLeaveAWell() {
        List<PathFinder.Step> steps = new Tunnel(WELL, BEDROCK, 6).leave(START, 1);
        assertNotNull(steps);
        assertEquals(70, steps.getLast().y());
        assertTrue(Tunnel.rises(START, steps.getFirst()));
        assertNull(new Tunnel(WELL, BEDROCK, 4).leave(START, 1));
    }

    @Test
    void prefersTheOreThatIsQuickToReachOverTheOneThatLooksClose() {
        Terrain corridor = (x, y, z) -> z == 0 && y >= 64 && y < 66 && x >= 0 && x < 9
            ? Terrain.Cell.OPEN : Terrain.Cell.SOLID;
        Vector3i buried = new Vector3i(-5, 65, 0);
        Vector3i visible = new Vector3i(9, 65, 0);
        Tunnel tunnel = new Tunnel(corridor, STONE, 0);
        Tunnel.Reach reach = tunnel.cheapest(START, List.of(buried, visible), 90);
        assertEquals(visible, reach.target());
        assertEquals(new PathFinder.Step(8, 64, 0), reach.steps().getLast());
        assertEquals(buried, tunnel.cheapest(START, List.of(buried), 90).target());
    }

    @Test
    void leavesOreThatCostsTooMuchAlone() {
        Tunnel tunnel = new Tunnel(GROUND, STONE, 0);
        assertNull(tunnel.cheapest(START, List.of(new Vector3i(0, 50, 0)), 12));
        assertNotNull(tunnel.cheapest(START, List.of(new Vector3i(3, 65, 0)), 12));
    }

    @Test
    void searchingAroundStaysCheap() {
        Terrain rock = (x, y, z) -> Terrain.Cell.SOLID;
        List<Vector3i> far = List.of(new Vector3i(90, 64, 0));
        for (int warm = 0; warm < 20; warm++) {
            new Tunnel(rock, STONE, 0).cheapest(START, far, 90);
        }
        long start = System.nanoTime();
        assertNull(new Tunnel(rock, STONE, 0).cheapest(START, far, 90));
        long millis = (System.nanoTime() - start) / 1_000_000;
        System.out.println("cheapest worst case " + millis + " ms");
        assertTrue(millis < 60, millis + " ms");
    }
}
