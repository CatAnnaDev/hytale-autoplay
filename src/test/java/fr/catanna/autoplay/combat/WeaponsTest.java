package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.items.Style;
import java.util.Objects;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class WeaponsTest {
    @Test
    void swingsOnlyAtWhatItFaces() {
        assertTrue(Weapons.aligned(Math.PI, -Math.PI + 0.1));
        assertFalse(Weapons.aligned(0, Math.PI / 2));
    }

    @Test
    void aSweepHitsEveryoneInFrontAndNobodyBehind() {
        Sweep arc = Moves.of(Style.SWORD).combo().getFirst().beats().getFirst().sweep();
        assertTrue(arc.touches(2.5, Math.toRadians(40), Sweep.BODY));
        assertTrue(arc.touches(3.1, 0, Sweep.BODY));
        assertFalse(arc.touches(3.5, 0, Sweep.BODY));
        assertTrue(arc.touches(3.5, 0, 1.4));
        assertFalse(arc.touches(2.5, Math.PI, Sweep.BODY));
        assertTrue(Moves.of(Style.SWORD).finisher().beats().getFirst().sweep().touches(2.5, Math.PI, Sweep.BODY));
        assertFalse(Moves.of(Style.DAGGERS).combo().getFirst().beats().getFirst().sweep()
            .touches(2, Math.toRadians(60), Sweep.BODY));
    }

    @Test
    void everyComboLastsAndHitsAsDeclared() {
        for (Style style : Style.values()) {
            Moves moves = Moves.of(style);
            assertEquals(style.seconds(), moves.combo().stream().mapToDouble(Flourish::seconds).sum(), 1e-3, style.name());
            if (style != Style.FISTS) {
                assertEquals(style.blows(), moves.combo().stream()
                    .map(flourish -> flourish.beats().getFirst().blow()).toList());
            }
        }
    }

    @Test
    void beatsAreOrderedAndFitTheirMove() {
        for (Style style : Style.values()) {
            Moves moves = Moves.of(style);
            Stream.of(moves.opener(), moves.finisher()).filter(Objects::nonNull).forEach(flourish -> {
                float last = 0;
                for (Flourish.Beat beat : flourish.beats()) {
                    assertTrue(beat.at() >= last && beat.at() <= flourish.seconds(), style + " " + beat);
                    last = beat.at();
                }
            });
        }
    }

    @Test
    void recognisesEveryFamily() {
        assertEquals(Style.DAGGERS, Style.of("Weapon_Daggers_Iron"));
        assertEquals(Style.SWORD, Style.of("Weapon_Sword_Crude"));
        assertEquals(Style.LONGSWORD, Style.of("Weapon_Longsword_Iron"));
        assertEquals(Style.FISTS, Style.of("Tool_Hatchet_Crude"));
    }
}
