package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.world.Hoard;
import java.util.List;
import org.junit.jupiter.api.Test;

class StraysTest {
    @Test
    void aTemporaryChestIsOnlyTakenWhenItsContentsFit() {
        Hoard.Good good = new Hoard.Good("Ore_Copper", 4, 0, 0, true);
        Hoard.Store store = new Hoard.Store(Hoard.Kind.CHEST, List.of(good, good), 16);
        assertTrue(Strays.fits(null, 0));
        assertTrue(Strays.fits(store, 2));
        assertFalse(Strays.fits(store, 1));
    }
}
