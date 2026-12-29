package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.items.Formula;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;

class KilnTest {
    private static final long SECOND = 1_000_000_000L;
    private static final Vector3d HOME = new Vector3d(0, 64, 0);
    private static final Formula BAR = smelt("Bar", "Furnace");
    private static final Formula LEATHER = smelt("Leather", "Tannery");

    private final Kiln kiln = new Kiln(firings -> {});

    private static Formula smelt(String output, String station) {
        return new Formula(output, 1, station, true, List.of(), null);
    }

    @Test
    void remembersEveryBenchLeftCooking() {
        kiln.fire(new Vector3i(5, 64, 0), BAR, 10, 100, 0);
        kiln.fire(new Vector3i(9, 64, 0), LEATHER, 2, 40, 0);
        assertEquals(10, kiln.pending(new MaterialQuantity("Bar", null, null, 1, null), HOME, (site, item) -> 0));
        assertTrue(kiln.cooks(BAR, HOME));
        assertNull(kiln.take(HOME, 39 * SECOND));
        assertEquals("Leather", kiln.take(HOME, 41 * SECOND).formula().output());
        assertFalse(kiln.cooks(LEATHER, HOME));
        assertTrue(kiln.holds(new Vector3i(5, 64, 0)));
    }

    @Test
    void doesNotCountOnAnOvenLeftFarBehind() {
        kiln.fire(new Vector3i(5, 64, 0), BAR, 10, 100, 0);
        Vector3d away = new Vector3d(600, 64, 0);
        assertFalse(kiln.cooks(BAR, away));
        assertEquals(0, kiln.pending(new MaterialQuantity("Bar", null, null, 1, null), away, (site, item) -> 0));
    }

    @Test
    void doesNotClimbOutOfTheMineForIt() {
        kiln.fire(new Vector3i(5, 64, 0), BAR, 1, 10, 0);
        assertNull(kiln.take(new Vector3d(0, 20, 0), 60 * SECOND));
    }

    @Test
    void aNightOfSleepFinishesTheCooking() {
        kiln.fire(new Vector3i(5, 64, 0), BAR, 10, 100, 0);
        kiln.hasten(1000, 10 * SECOND);
        assertEquals("Bar", kiln.take(HOME, 10 * SECOND).formula().output());
        kiln.fire(new Vector3i(5, 64, 0), BAR, 10, 100, 0);
        kiln.hasten(20, 10 * SECOND);
        assertNull(kiln.take(HOME, 79 * SECOND));
        assertEquals("Bar", kiln.take(HOME, 80 * SECOND).formula().output());
    }

    @Test
    void neverForgetsAnOvenAndDoesNotCountItsOutputTwice() {
        kiln.fire(new Vector3i(5, 64, 0), BAR, 10, 100, 0);
        assertEquals(6, kiln.pending(new MaterialQuantity("Bar", null, null, 1, null), HOME, (site, item) -> 4));
        assertEquals("Bar", kiln.take(HOME, 7200 * SECOND).formula().output());
    }
}
