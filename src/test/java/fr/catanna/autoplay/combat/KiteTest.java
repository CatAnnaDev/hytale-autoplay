package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class KiteTest {
    private static Foe foe(double blow, double windup, double speed) {
        return new Foe(null, "knight", new Vector3d(), 6, 226, 226, new Bite(blow, 0.6, windup, 3.4), true, speed);
    }

    @Test
    void shootsWhateverIsTooSlowToCatchIt() {
        assertTrue(Kite.suits(foe(34, 0.167, 3)));
        assertFalse(Kite.suits(foe(34, 0.167, 9)));
        assertTrue(Kite.suits(foe(4, 0.167, 3)));
        assertTrue(Kite.suits(foe(34, 0.7, 3)));
    }

    @Test
    void walksAwayFarEnoughBeforeDrawingAgain() {
        Kite kite = new Kite(null, null);
        assertFalse(kite.retreats(8));
        assertTrue(kite.retreats(5));
        assertTrue(kite.retreats(8));
        assertFalse(kite.retreats(11));
    }

}
