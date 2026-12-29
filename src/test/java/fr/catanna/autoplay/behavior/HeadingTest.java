package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.items.Step;
import java.util.List;
import org.junit.jupiter.api.Test;

class HeadingTest {
    private static final long MINUTE = 60_000_000_000L;

    private final Heading heading = new Heading();

    private static Step.Gather ore(int missing) {
        return new Step.Gather(new MaterialQuantity("Ore_Cobalt", null, null, 1, null), missing);
    }

    @Test
    void keepsItsCourseUntilItTakesTooLong() {
        assertTrue(heading.follow("Helmet", () -> List.of("Helmet", "Boots"), 0));
        assertFalse(heading.follow("Helmet", () -> List.of("Helmet", "Boots"), MINUTE));
        assertEquals("Helmet", heading.favoured(14 * MINUTE));
        assertNull(heading.favoured(16 * MINUTE));
    }

    @Test
    void remembersWhatItPutAsideAndWhatItFinished() {
        heading.follow("Helmet", () -> List.of("Helmet", "Boots"), 0);
        heading.follow("Boots", () -> List.of("Helmet", "Boots"), MINUTE);
        assertEquals("Helmet", heading.asides().getFirst().goal());
        heading.follow("Helmet", () -> List.of("Helmet"), 2 * MINUTE);
        assertEquals(List.of(), heading.asides());
        assertEquals(List.of("Boots"), heading.done());
    }

    @Test
    void choresWaitForTheEndOfAStepButNeverForever() {
        heading.follow("Helmet", () -> List.of("Helmet"), 0);
        heading.take(ore(8), material -> 4, 0);
        assertTrue(heading.midway(material -> 11, MINUTE));
        assertFalse(heading.midway(material -> 12, MINUTE));
        assertFalse(heading.midway(material -> 4, 3 * MINUTE));
        heading.take(ore(6), material -> 6, 3 * MINUTE);
        assertFalse(heading.midway(material -> 6, 3 * MINUTE));
    }

    @Test
    void showsProgressAndUrgentNeedsFirst() {
        assertEquals("[======------]  4/8", Diary.bar(4, 8));
        assertEquals("!! Repas 1   ! Sac 4 libres   Vie 90%", Need.line(List.of(
            new Need("Vie", 0.9, "90%"), new Need("Sac", 0.4, "4 libres"), new Need("Repas", 0.1, "1"))));
    }
}
