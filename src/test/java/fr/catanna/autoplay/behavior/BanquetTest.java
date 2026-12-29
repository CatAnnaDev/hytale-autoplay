package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.catanna.autoplay.behavior.Banquet.Occasion;
import fr.catanna.autoplay.combat.Bite;
import fr.catanna.autoplay.combat.Foe;
import java.util.List;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class BanquetTest {
    private static Foe foe(double distance, double blow, boolean hunting) {
        return new Foe(null, "Trork", new Vector3d(distance, 0, 0), distance, 40, 40, new Bite(blow, 1), hunting);
    }

    private static Occasion judge(boolean storming, Foe... foes) {
        return Banquet.judge(storming, 100, 10, List.of(foes), 1);
    }

    @Test
    void feastsBeforeAHardButWinnableFight() {
        assertEquals(Occasion.BATTLE, judge(false, foe(18, 12, false)));
        assertEquals(Occasion.NONE, judge(false, foe(18, 2, false)));
        assertEquals(Occasion.NONE, judge(false, foe(18, 60, false)));
    }

    @Test
    void neverSitsDownUnderAttack() {
        assertEquals(Occasion.NONE, judge(true, foe(18, 12, true)));
        assertEquals(Occasion.NONE, judge(true, foe(6, 12, false)));
    }

    @Test
    void feastsBeforeTheBreachButNotForAWalk() {
        assertEquals(Occasion.BATTLE, judge(true));
        assertEquals(Occasion.NONE, judge(false));
    }
}
