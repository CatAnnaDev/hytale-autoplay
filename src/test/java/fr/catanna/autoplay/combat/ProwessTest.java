package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class ProwessTest {
    private static final List<Foe> PACK =
        List.of(new Foe(null, "test", new Vector3d(), 2, 50, 50, new Bite(20, 1), true));

    private final Prowess prowess = new Prowess();

    @Test
    void growsBolderAfterACleanFight() {
        double before = prowess.share();
        prowess.feel(5, 100, PACK);
        prowess.feel(5, 95, PACK);
        prowess.conclude();
        assertTrue(prowess.share() < before);
    }

    @Test
    void growsWarierAfterADeath() {
        double before = prowess.share();
        prowess.feel(5, 100, PACK);
        prowess.feel(5, 95, PACK);
        prowess.defeat();
        double after = prowess.share();
        assertTrue(after > before);
        prowess.conclude();
        assertEquals(after, prowess.share());
    }
}
