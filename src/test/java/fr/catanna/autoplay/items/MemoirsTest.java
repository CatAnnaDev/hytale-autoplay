package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MemoirsTest {
    @Test
    void visitsTheTempleOnceToAwaken() {
        assertTrue(Memoirs.due(0, 0));
        assertFalse(Memoirs.due(48, 0));
    }

    @Test
    void stopsByWhenItPassesNear() {
        assertTrue(Memoirs.worthwhile(12, 30, 80));
        assertTrue(Memoirs.worthwhile(4, 22, 80));
        assertFalse(Memoirs.worthwhile(4, 30, 80));
        assertFalse(Memoirs.worthwhile(40, 30, 400));
        assertFalse(Memoirs.worthwhile(0, 30, 10));
    }

    @Test
    void returnsOnlyWhenNoMemoryFitsAnymore() {
        assertFalse(Memoirs.due(48, 25));
        assertFalse(Memoirs.due(48, 47));
        assertTrue(Memoirs.due(48, 48));
    }
}
