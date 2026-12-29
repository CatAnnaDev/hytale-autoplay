package fr.catanna.autoplay.world;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RealmTest {
    @Test
    void aCreatureWithoutAnyMoonNeverComes() {
        assertTrue(Realm.never(new double[] {0, 0, 0, 0, 0}));
    }

    @Test
    void oneMoonIsEnough() {
        assertFalse(Realm.never(new double[] {0, 0, 1, 0, 0}));
        assertFalse(Realm.never(null));
    }
}
