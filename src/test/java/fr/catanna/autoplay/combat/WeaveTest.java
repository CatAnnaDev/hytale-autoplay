package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.component.Ref;
import java.util.List;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class WeaveTest {
    private static Bite shot(double windup, double speed, double blast) {
        return Bite.of(new Shot(20, 2, windup, speed, blast));
    }

    @Test
    void stepsAsideOnlyWhenTheFlightLeavesTime() {
        assertTrue(Weave.clears(shot(1, 50, 0), 9, Weave.STRIDE));
        assertFalse(Weave.clears(shot(1, 50, 0), 8, Weave.STRIDE));
        assertTrue(Weave.clears(shot(1, 30, 0), 6, Weave.STRIDE));
        assertFalse(Weave.clears(shot(1, 30, 0), 6, Weave.STRIDE * Weave.DRAWN_SHARE));
        assertFalse(Weave.clears(shot(1, 100, 0), 15, Weave.STRIDE));
        assertFalse(Weave.clears(shot(0.2, 20, 5), 10, Weave.STRIDE));
    }

    @Test
    void startsMovingBeforeTheRelease() {
        Bite orb = shot(1, 30, 0);
        assertFalse(Weave.due(0.7, orb, 12));
        assertTrue(Weave.due(0.8, orb, 12));
        assertFalse(Weave.due(1.1, orb, 12));
        assertFalse(Weave.due(1.6, orb, 12));
    }

    @Test
    void dodgesAnArrowWhenItArrivesNotWhenItLeaves() {
        Bite arrow = shot(0.5, 50, 0);
        assertFalse(Reflex.dodgeNow(0.5f, arrow, 15));
        assertTrue(Reflex.dodgeNow(0.7f, arrow, 15));
        assertFalse(Reflex.braces(0.3f, arrow, 15));
        assertTrue(Reflex.braces(0.45f, arrow, 15));
    }

    @Test
    void answersTheBlowThatLandsFirst() {
        Alarm soon = alarm(new Bite(15, 2, 0.4, 2.5), 0.3f);
        Alarm later = alarm(new Bite(30, 2, 1.8, 2.5), 0.3f);
        assertTrue(soon.graver(later));
        assertFalse(later.graver(soon));
    }

    @Test
    void aBlowAlreadyPastNeverHidesTheNext() {
        Alarm past = alarm(new Bite(36, 2, 1, 2.5), 1.2f);
        Alarm next = alarm(new Bite(24, 2, 1, 2.5), 0.9f);
        assertTrue(next.graver(past));
        assertFalse(past.graver(next));
    }

    @Test
    void doesNotStrafeWithAFighterInItsFace() {
        assertTrue(Lookout.pressed(List.of(foe(2, new Bite(15, 2)))));
        assertFalse(Lookout.pressed(List.of(foe(8, new Bite(15, 2)), foe(2, shot(1, 30, 0)))));
    }

    @Test
    void leavesTheRingThroughItsWidestGap() {
        assertEquals(-Math.PI / 2, Huddle.escape(new double[] {0, Math.PI / 2, Math.PI}).getAsDouble(), 1e-9);
        assertTrue(Huddle.escape(new double[] {0, 0.5, 1}).isEmpty());
        assertTrue(Huddle.escape(new double[] {0}).isEmpty());
        Huddle huddle = new Huddle();
        double[] ring = {0, 2, 4};
        assertTrue(huddle.leave(0.1f, ring, true).isEmpty());
        assertTrue(huddle.leave(0.1f, ring, false).isPresent());
        assertTrue(huddle.leave(0.4f, ring, false).isPresent());
        assertTrue(huddle.leave(0.2f, ring, false).isEmpty());
        assertTrue(huddle.leave(1, ring, false).isPresent());
    }

    private static Alarm alarm(Bite bite, float seen) {
        return new Alarm(foe(2, bite), bite, new Vector3d(), 2, seen);
    }

    private static Foe foe(double distance, Bite bite) {
        return new Foe(new Ref<>(null), "test", new Vector3d(), distance, 61, 61, bite, true);
    }
}
