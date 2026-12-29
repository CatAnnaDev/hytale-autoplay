package fr.catanna.autoplay.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DimensionTest {
    @Test
    void namesTellTheInstanceKind() {
        assertEquals(Dimension.ORBIS, Dimension.of("default"));
        assertEquals(Dimension.TEMPLE, Dimension.of("instance-Forgotten_Temple-1b2c"));
        assertEquals(Dimension.TEMPLE, Dimension.of("instance-Forgotten_Temple_Goblins-1b2c"));
        assertEquals(Dimension.BREACH, Dimension.of("instance-Portals-Portals_Goblins-1b2c"));
        assertEquals(Dimension.DEEPWORKS, Dimension.of("instance-The_Deepworks-1b2c"));
        assertEquals(Dimension.FRAGMENT, Dimension.of("instance-Portals-Portals_Oasis-1b2c"));
    }

    @Test
    void onlyInstancesAreForeignAndOnlySomeRob() {
        assertFalse(Dimension.ORBIS.foreign());
        assertTrue(Dimension.FRAGMENT.foreign());
        assertTrue(Dimension.BREACH.robs());
        assertFalse(Dimension.DEEPWORKS.robs());
        assertTrue(Dimension.DEEPWORKS.sealed());
        assertFalse(Dimension.BREACH.sealed());
    }
}
