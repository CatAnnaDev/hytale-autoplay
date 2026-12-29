package fr.catanna.autoplay.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;

class AnchorsTest {
    private static final Vector3i HERE = new Vector3i(0, 64, 0);

    private static Vector3i at(int x) {
        return new Vector3i(x, 64, 0);
    }

    @Test
    void replacesOnlyTheBedsTooClose() {
        assertEquals(List.of(), Anchors.replaced(List.of(at(500), at(900)), HERE, 500, 3));
        assertEquals(List.of(0, 2), Anchors.replaced(List.of(at(100), at(900), at(-499)), HERE, 500, 3));
    }

    @Test
    void givesUpTheFarthestWhenFull() {
        assertEquals(List.of(1), Anchors.replaced(List.of(at(600), at(5000), at(900)), HERE, 500, 3));
        assertEquals(List.of(0), Anchors.replaced(List.of(at(10), at(5000), at(900)), HERE, 500, 3));
    }
}
