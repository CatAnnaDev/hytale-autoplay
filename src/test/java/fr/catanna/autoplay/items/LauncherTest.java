package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LauncherTest {
    private static final Launcher CROSSBOW = new Launcher("Weapon_Crossbow_Iron", true, 10, 13);
    private static final Launcher IRON = Launcher.bow("Weapon_Shortbow_Iron", 19);
    private static final Launcher ADAMANTITE = Launcher.bow("Weapon_Shortbow_Adamantite", 29);

    @Test
    void timesTheKill() {
        assertEquals(6, CROSSBOW.shots(61));
        assertEquals(4.4, CROSSBOW.killing(61), 1e-9);
        assertEquals(4, IRON.shots(61));
        assertEquals(5.75, IRON.killing(61), 1e-9);
    }

    @Test
    void takesTheWeaponThatKillsFirst() {
        assertTrue(CROSSBOW.beats(IRON, 61, Double.POSITIVE_INFINITY));
        assertFalse(CROSSBOW.beats(IRON, 15, Double.POSITIVE_INFINITY));
        assertFalse(CROSSBOW.beats(ADAMANTITE, 226, Double.POSITIVE_INFINITY));
    }

    @Test
    void prefersOneGoodArrowWhenTheEnemyIsComing() {
        assertTrue(IRON.beats(CROSSBOW, 124, 1.35));
        assertFalse(CROSSBOW.beats(IRON, 124, 1.35));
    }

    @Test
    void countsTheArrowsLeft() {
        assertFalse(CROSSBOW.supplied(61, 5));
        assertTrue(IRON.supplied(61, 5));
    }
}
