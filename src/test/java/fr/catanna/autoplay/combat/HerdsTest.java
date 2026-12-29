package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.server.core.asset.type.attitude.Attitude;
import org.junit.jupiter.api.Test;

class HerdsTest {
    @Test
    void sparesFriendsAndNeutralPeople() {
        assertTrue(Herds.fair(Attitude.NEUTRAL, true));
        assertTrue(Herds.fair(Attitude.HOSTILE, false));
        assertFalse(Herds.fair(Attitude.NEUTRAL, false));
        assertFalse(Herds.fair(Attitude.FRIENDLY, true));
        assertFalse(Herds.fair(Attitude.REVERED, true));
    }
}
