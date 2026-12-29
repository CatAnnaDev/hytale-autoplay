package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ToolsTest {
    @Test
    void countsHitsLikeTheGame() {
        assertEquals(34, Tools.hits(0.03f));
        assertEquals(7, Tools.hits(0.15f));
        assertEquals(4, Tools.hits(0.25f));
        assertEquals(1, Tools.hits(1f));
        assertEquals(Tools.IMPOSSIBLE, Tools.hits(0f));
    }
}
