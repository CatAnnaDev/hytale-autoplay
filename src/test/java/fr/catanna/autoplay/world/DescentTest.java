package fr.catanna.autoplay.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import fr.catanna.autoplay.world.Descent.Kind;
import java.util.List;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class DescentTest {
    private static final List<Descent.Stop> ROUTE = Descent.DEEPWORKS;

    @Test
    void startsAtTheEntranceAndEndsInTheArena() {
        assertEquals(0, Descent.resume(ROUTE, new Vector3d(0.5, 288, 22.5), ROUTE.size() - 1));
        assertSame(Kind.ARENA, ROUTE.getLast().kind());
    }

    @Test
    void bothGeneratorsComeBeforeTheTrashDoor() {
        long before = ROUTE.stream().takeWhile(stop -> !stop.name().equals("la porte des dechets"))
            .filter(stop -> stop.kind() == Kind.SWITCH).count();
        assertEquals(2, before);
    }

    @Test
    void respawnResumesAtTheCheckpointButNeverAheadOfProgress() {
        Vector3d fifth = new Vector3d(296.5, 132, -73.5);
        assertEquals("le relais 5", ROUTE.get(Descent.resume(ROUTE, fifth, ROUTE.size() - 1)).name());
        assertEquals("le relais 4", ROUTE.get(Descent.resume(ROUTE, new Vector3d(267.5, 135, -34.5), 8)).name());
        assertEquals(3, Descent.resume(ROUTE, fifth, 3));
    }
}
