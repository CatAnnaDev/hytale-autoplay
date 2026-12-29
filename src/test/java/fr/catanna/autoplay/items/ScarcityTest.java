package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import org.junit.jupiter.api.Test;

class ScarcityTest {
    private static final long MINUTE = 60_000_000_000L;
    private static final MaterialQuantity VENOM = new MaterialQuantity("Ingredient_Sac_Venom", null, null, 1, null);

    private final Scarcity scarcity = new Scarcity();

    @Test
    void despairsOnlyAfterAQuarterOfAnHourOfMisses() {
        for (int minute = 0; minute < 15; minute++) {
            scarcity.miss(VENOM, minute * MINUTE);
            assertFalse(scarcity.hopeless(VENOM, minute * MINUTE));
        }
        scarcity.miss(VENOM, 15 * MINUTE);
        assertTrue(scarcity.hopeless(VENOM, 15 * MINUTE));
        assertFalse(scarcity.hopeless(VENOM, 21 * MINUTE));
    }

    @Test
    void aFindOrALongPauseStartsOver() {
        scarcity.miss(VENOM, 0);
        scarcity.miss(VENOM, 20 * MINUTE);
        assertFalse(scarcity.hopeless(VENOM, 20 * MINUTE));
        scarcity.find(VENOM);
        assertFalse(scarcity.hopeless(VENOM, 20 * MINUTE));
    }
}
