package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

class VentureTest {
    private static Muster muster(int tier, int meals, int arrows, boolean bow, int free, double vigor) {
        return new Muster(tier, meals, arrows, bow, free, vigor);
    }

    @Test
    void preparedExplorerLacksNothing() {
        assertNull(Venture.DEEPWORKS.lacking(muster(4, 10, 120, true, 8, 1)));
        assertNull(Venture.BREACH.lacking(muster(2, 4, 24, true, 6, 0.9)));
    }

    @Test
    void everyShortageIsNamed() {
        assertEquals("une armure plus solide", Venture.DEEPWORKS.lacking(muster(3, 10, 120, true, 8, 1)));
        assertEquals("des forces", Venture.DEEPWORKS.lacking(muster(4, 10, 120, true, 8, 0.5)));
        assertEquals("3 repas", Venture.DEEPWORKS.lacking(muster(4, 7, 120, true, 8, 1)));
        assertEquals("un arc", Venture.DEEPWORKS.lacking(muster(4, 10, 120, false, 8, 1)));
        assertEquals("20 fleches", Venture.DEEPWORKS.lacking(muster(4, 10, 100, true, 8, 1)));
        assertEquals("de la place dans le sac", Venture.DEEPWORKS.lacking(muster(4, 10, 120, true, 2, 1)));
    }

    @Test
    void theEasiestOpenVentureComesFirst() {
        assertNull(Venture.choose(2, venture -> true));
        assertSame(Venture.WINDSURF, Venture.choose(5, venture -> true));
        assertSame(Venture.DEEPWORKS, Venture.choose(4, venture -> venture == Venture.DEEPWORKS));
        assertNull(Venture.choose(4, venture -> venture == Venture.HEDERA));
    }
}
