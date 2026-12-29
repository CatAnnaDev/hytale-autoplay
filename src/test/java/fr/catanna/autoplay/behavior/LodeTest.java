package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.joml.Vector3d;
import java.util.List;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;

class LodeTest {
    @Test
    void followsTheWholeVeinNearestFirst() {
        Set<Vector3i> ore = Set.of(new Vector3i(0, 0, 0), new Vector3i(1, 0, 0), new Vector3i(2, 1, 1),
            new Vector3i(3, 2, 1), new Vector3i(8, 0, 0));
        Lode lode = new Lode();
        lode.trace(new Vector3i(0, 0, 0), ore::contains);
        assertEquals(3, lode.around(new Vector3i()).size());
        assertEquals(new Vector3i(1, 0, 0), lode.around(new Vector3i()).getFirst());
        lode.take(new Vector3i(1, 0, 0));
        assertEquals(new Vector3i(2, 1, 1), lode.around(new Vector3i()).getFirst());
    }

    @Test
    void aBigVeinStaysBounded() {
        Lode lode = new Lode();
        lode.trace(new Vector3i(), block -> true);
        assertTrue(lode.around(new Vector3i()).size() < Lode.LARGEST + 27);
    }

    @Test
    void ignoresWhatItThrewAwayHereButNotElsewhere() {
        Litter litter = new Litter();
        litter.add("Rubble_Stone", new Vector3d(0, 64, 0));
        assertTrue(litter.contains("Rubble_Stone", new Vector3d(5, 64, 0)));
        assertFalse(litter.contains("Rubble_Stone", new Vector3d(20, 64, 0)));
        assertFalse(litter.contains("Ore_Copper", new Vector3d(0, 64, 0)));
    }

    @Test
    void followsATrunkDownToItsRoot() {
        Lode trunk = new Lode();
        trunk.descend(new Vector3i(0, 123, 0), block -> block.y > 120);
        assertEquals(List.of(new Vector3i(0, 122, 0), new Vector3i(0, 121, 0)),
            trunk.around(new Vector3i(0, 123, 0)));
    }
}
