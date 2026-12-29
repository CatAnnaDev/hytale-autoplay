package fr.catanna.autoplay.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.world.Terrain;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class RaceTest {
    private static final PathFinder.Step START = new PathFinder.Step(0, 64, 0);
    private static final PathFinder.Step GOAL = new PathFinder.Step(60, 64, 0);
    private static final Terrain WALLED = (x, y, z) -> y < 64 || x == 20 && y < 80 && z > -30
        ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;
    private static final Terrain BOXED = (x, y, z) -> y < 64 || Math.abs(x) == 5 || Math.abs(z) == 5
        ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;

    @Test
    void theRaceFindsTheSameRouteAsASingleSearch() {
        Route alone = new PathFinder(WALLED).route(START, GOAL);
        Route raced = Race.run(WALLED, Works.NONE, START, GOAL, 0);
        assertTrue(raced.complete());
        assertEquals(alone.steps(), raced.steps());
    }

    @Test
    void aClosedRoomEndsTheRaceWithoutARoute() {
        assertFalse(Race.run(BOXED, Works.NONE, START, GOAL, 0).complete());
    }

    @Test
    void questionsAskedTogetherShareOneFlood() {
        AtomicInteger looks = new AtomicInteger();
        PathFinder finder = new PathFinder((x, y, z) -> {
            looks.incrementAndGet();
            return BOXED.at(x, y, z);
        });
        assertNull(finder.nearest(0, 64, 0, step -> step.x() > 10));
        int first = looks.get();
        assertEquals(new PathFinder.Step(3, 64, 0), finder.nearest(0, 64, 0, step -> step.x() == 3).getLast());
        assertNull(finder.nearest(0, 64, 0, step -> step.x() < -10));
        assertEquals(first, looks.get());
    }

    @Test
    void aFloodCutShortByAnAnswerGoesOnWithTheNextQuestion() {
        PathFinder finder = new PathFinder(WALLED);
        finder.nearest(0, 64, 0, step -> step.x() == 2);
        assertEquals(new PathFinder(WALLED).nearest(0, 64, 0, step -> step.x() == 12 && step.z() == 3),
            finder.nearest(0, 64, 0, step -> step.x() == 12 && step.z() == 3));
    }
}
