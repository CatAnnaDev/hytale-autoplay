package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.List;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class TriageTest {
    private static final Bite SPELL = Bite.of(new Shot(25, 1.8, 1, 20, 0));
    private static final Bite SWORD = new Bite(20, 1.8);

    private final Ref<EntityStore> mage = new Ref<>(null, 1);
    private final Ref<EntityStore> soldier = new Ref<>(null, 2);
    private final Triage triage = new Triage();

    private Foe mage(double distance, float health) {
        return new Foe(mage, "Mage", new Vector3d(), distance, health, 60, SPELL, true, 5);
    }

    private Foe soldier(double distance) {
        return new Foe(soldier, "Soldier", new Vector3d(), distance, 60, 60, SWORD, true, 8);
    }

    private Foe after(float seconds, List<Foe> foes) {
        Foe chosen = null;
        for (float spent = 0; spent < seconds; spent += 0.1f) {
            chosen = triage.pick(0.1f, foes, chosen, 18);
        }
        return chosen;
    }

    @Test
    void meetsTheSwordsmanWhoWouldCatchItBeforeTheMage() {
        assertTrue(Triage.intercepted(mage(14, 60), List.of(mage(14, 60), soldier(8))));
        assertFalse(Triage.intercepted(mage(6, 60), List.of(mage(6, 60), soldier(14))));
        Foe near = soldier(8);
        assertSame(near, triage.pick(0.1f, List.of(mage(14, 60), near), null, 18));
    }

    @Test
    void leavesAMageItCannotCatchForAnotherFoe() {
        Foe runaway = mage(10, 60);
        Foe other = soldier(60);
        Foe chosen = triage.pick(0.1f, List.of(runaway), null, 18);
        assertSame(runaway, chosen);
        for (float spent = 0; spent <= Triage.PATIENCE_SECONDS; spent += 0.5f) {
            chosen = triage.pick(0.5f, List.of(runaway, other), runaway, 18);
        }
        assertSame(other, chosen);
        assertTrue(triage.aside(runaway));
        Foe back = mage(2, 60);
        assertSame(back, triage.pick(0.1f, List.of(back), null, 18));
    }

    @Test
    void attacksTheLastMageToTheEnd() {
        Foe last = mage(10, 60);
        assertSame(last, after(Triage.PATIENCE_SECONDS * 2, List.of(last)));
        Foe near = mage(5, 60);
        assertSame(near, after(60, List.of(near)));
        assertNull(after(Triage.LAST_PATIENCE_SECONDS + 1, List.of(last)));
    }

    @Test
    void neverTurnsItsBackOnAShooter() {
        assertTrue(Triage.pressed(List.of(mage(12, 60))));
        assertFalse(Triage.pressed(List.of(soldier(20))));
    }

    @Test
    void keepsATargetItHurts() {
        Foe chosen = null;
        for (int hit = 0; hit < 20; hit++) {
            Foe hurt = mage(10, 60 - hit);
            chosen = triage.pick(1, List.of(hurt), chosen, 18);
            assertSame(hurt, chosen);
        }
        assertEquals(19, triage.wounds());
    }
}
