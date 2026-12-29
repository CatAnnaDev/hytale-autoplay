package fr.catanna.autoplay.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.catanna.autoplay.world.Blueprint;
import java.util.List;
import org.joml.Vector3dc;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;

class CrewTest {
    private record Digger(Blueprint.Box home) implements Crew.Labor {
        @Override
        public double effort(int block) {
            return 1;
        }

        @Override
        public int bricks() {
            return 0;
        }

        @Override
        public List<Vector3dc> perils() {
            return List.of();
        }
    }

    private static final Blueprint.Box HOME = new Blueprint.Box(new Vector3i(0, 10, 0), new Vector3i(6, 15, 6));

    @Test
    void theWallsOfTheHouseAreAvoided() {
        assertEquals(Crew.HOME_TOLL, new Digger(HOME).toll(0, 12, 3));
    }

    @Test
    void theRestOfTheWorldIsFree() {
        assertEquals(0, new Digger(HOME).toll(-1, 12, 3));
        assertEquals(0, new Digger(null).toll(0, 12, 3));
    }
}
