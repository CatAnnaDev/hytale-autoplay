package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Set;
import org.joml.Vector3d;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;

class TrailTest {
    private static final long HOUR = 3_600_000_000_000L;
    private static final Vector3d HOME = new Vector3d(0, 64, 0);

    private final Trail trail = new Trail();

    @Test
    void returnsToTheNearestSightingOfAUsefulCreature() {
        trail.remember("Sheep", new Vector3d(100.5, 64, 0), 0);
        trail.remember("Sheep", new Vector3d(-60.5, 64, 0), 0);
        trail.remember("Wolf_Black", new Vector3d(10, 64, 0), 0);
        assertEquals(new Vector3i(-61, 64, 0), trail.nearest(Set.of("Sheep"), HOME, 300, 1));
    }

    @Test
    void ignoresWhatIsTooFarOrTooOld() {
        trail.remember("Sheep", new Vector3d(400, 64, 0), 0);
        assertNull(trail.nearest(Set.of("Sheep"), HOME, 300, 1));
        trail.remember("Sheep", new Vector3d(50, 64, 0), 0);
        assertNull(trail.nearest(Set.of("Sheep"), HOME, 300, HOUR));
    }

    @Test
    void forgetsAPlaceFoundEmpty() {
        trail.remember("Sheep", new Vector3d(50, 64, 0), 0);
        trail.forget(Set.of("Sheep"), new Vector3i(50, 64, 0));
        assertNull(trail.nearest(Set.of("Sheep"), HOME, 300, 1));
    }

    @Test
    void staysAwayFromAPlaceItHadToLeave() {
        trail.remember("Sheep", new Vector3d(50, 64, 0), 0);
        trail.bar(new Vector3i(50, 64, 0), 0);
        trail.remember("Sheep", new Vector3d(51, 64, 0), 1);
        assertNull(trail.nearest(Set.of("Sheep"), HOME, 300, 2));
    }
}
