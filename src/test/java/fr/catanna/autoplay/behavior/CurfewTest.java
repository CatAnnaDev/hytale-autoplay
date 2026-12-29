package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import fr.catanna.autoplay.items.Muster;
import org.junit.jupiter.api.Test;

class CurfewTest {
    private static final double FOREVER = Double.POSITIVE_INFINITY;
    private static final Muster FINE = new Muster(3, 4, 30, true, 5, 1);

    @Test
    void healthyExplorerStays() {
        assertNull(Curfew.call(400, 90, FINE, false));
        assertNull(Curfew.call(FOREVER, 900, FINE, false));
    }

    @Test
    void leavesEarlierWhenTheExitIsFar() {
        assertNull(Curfew.call(200, 60, FINE, false));
        assertEquals("le temps presse", Curfew.call(200, 600, FINE, false));
    }

    @Test
    void troubleEndsTheRaid() {
        assertEquals("sac plein", Curfew.call(FOREVER, 5, new Muster(3, 4, 30, true, 0, 1), false));
        assertEquals("plus rien pour se soigner",
            Curfew.call(FOREVER, 5, new Muster(3, 0, 30, true, 5, 0.4), false));
        assertEquals("une mort de trop", Curfew.call(FOREVER, 5, FINE, true));
    }
}
