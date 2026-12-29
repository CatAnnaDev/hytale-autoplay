package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.List;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class StrategyTest {
    private static final Bite SPELL = Bite.of(new Shot(25, 1.8, 1, 20, 0));
    private static final Bite SWORD = new Bite(20, 1.8);
    private static final Bite AXE = new Bite(27, 1);

    private static Strategy.Means means(double health, double arrows, boolean cover) {
        return new Strategy.Means(health, 18, 2.5, arrows, 1000, 0.41, 1, cover, 4);
    }

    private static Foe foe(Ref<EntityStore> ref, double distance) {
        return new Foe(ref, "walled", new Vector3d(), distance, 60, 60, AXE, true, 8);
    }

    private static Foe foe(String name, double distance, float health, Bite bite, double speed) {
        return new Foe(new Ref<>(null), name, new Vector3d(), distance, health, health, bite, true, speed);
    }

    @Test
    void neverRunsFromAFightItWins() {
        Strategy.Plan plan = Strategy.choose(means(105, 12, true), List.of(foe("mage", 12, 60, SPELL, 5)), null);
        assertTrue(plan.wins());
        assertNotEquals(Strategy.Manner.RETREAT, plan.manner());
    }

    @Test
    void finishesALoneMageAtHand() {
        Strategy.Plan plan = Strategy.choose(means(60, 0, true), List.of(foe("mage", 5, 30, SPELL, 5)), null);
        assertEquals(Strategy.Manner.CHARGE, plan.manner());
    }

    @Test
    void takesTheSwordsmanOutOfTheMagesSight() {
        Foe soldier = foe("soldier", 8, 60, SWORD, 8);
        Strategy.Plan plan = Strategy.choose(means(105, 0, true), List.of(foe("mage", 14, 60, SPELL, 5), soldier), null);
        assertEquals(Strategy.Manner.SHELTER, plan.manner());
        assertSame(soldier, plan.target());
        assertNotEquals(Strategy.Manner.SHELTER, Strategy.choose(means(105, 0, false),
            List.of(foe("mage", 14, 60, SPELL, 5), soldier), null).manner());
    }

    @Test
    void retreatsOnlyWhenItLosesAndCanGetAway() {
        List<Foe> slow = List.of(foe("a", 12, 200, AXE, 5), foe("b", 13, 200, AXE, 5), foe("c", 14, 200, AXE, 5));
        assertEquals(Strategy.Manner.RETREAT, Strategy.choose(means(40, 0, false), slow, null).manner());
        List<Foe> fast = List.of(foe("a", 5, 200, AXE, 10), foe("b", 6, 200, AXE, 10));
        assertNotEquals(Strategy.Manner.RETREAT, Strategy.choose(means(40, 0, false), fast, null).manner());
    }

    @Test
    void shootsAFarArcherInsteadOfWalkingIntoItsArrows() {
        assertEquals(Strategy.Manner.SKIRMISH,
            Strategy.choose(means(105, 14, false), List.of(foe("hunter", 25, 61, SPELL, 8)), null).manner());
    }

    @Test
    void prefersItsBowToARushWhileNobodyIsNear() {
        for (double distance : new double[] {6, 12, 20}) {
            List<Foe> pair = List.of(foe("axe", distance, 60, AXE, 8), foe("mage", distance + 3, 60, SPELL, 5));
            assertNotEquals(Strategy.Manner.CHARGE, Strategy.choose(means(200, 8, false), pair, null).manner());
        }
    }

    @Test
    void countsTheArrowsItReallyHas() {
        List<Foe> far = List.of(foe("mage", 20, 200, SPELL, 5));
        Strategy.Means rich = new Strategy.Means(300, 18, 2.5, 12, 1000, 0.41, 1, false, 4);
        Strategy.Means poor = new Strategy.Means(300, 18, 2.5, 12, 20, 0.41, 1, false, 4);
        assertTrue(Forecast.of(rich, far, Strategy.Manner.CHARGE, 0).seconds()
            == Forecast.of(poor, far, Strategy.Manner.CHARGE, 0).seconds());
        assertNotEquals(Forecast.of(rich, far, Strategy.Manner.SKIRMISH, 0).seconds(),
            Forecast.of(poor, far, Strategy.Manner.SKIRMISH, 0).seconds());
    }

    @Test
    void aNarrowPassageMakesACrowdBearable() {
        List<Foe> crowd = List.of(foe("a", 3, 60, AXE, 8), foe("b", 3, 60, AXE, 8), foe("c", 3, 60, AXE, 8), foe("d", 3, 60, AXE, 8));
        Strategy.Means wide = new Strategy.Means(105, 18, 2.5, 0, 0, 0.41, 1, false, 4);
        Strategy.Means narrow = new Strategy.Means(105, 18, 2.5, 0, 0, 0.41, 1, false, 1);
        assertTrue(Forecast.of(narrow, crowd, Strategy.Manner.CHARGE, 0).harm()
            < Forecast.of(wide, crowd, Strategy.Manner.CHARGE, 0).harm());
    }

    @Test
    void forgetsAFoeBehindAWallThatNeverComes() {
        Siege siege = new Siege();
        Foe walled = foe("walled", 9, 60, AXE, 8);
        assertEquals(1, siege.engaged(1, List.of(walled), foe -> false).size());
        assertTrue(siege.engaged(Siege.IDLE_SECONDS, List.of(walled), foe -> false).isEmpty());
        assertEquals(1, siege.engaged(0.1f, List.of(foe(walled.ref(), 6)), foe -> true).size());
    }

    @Test
    void waitsForARusherOnlyForAWhile() {
        Ebb ebb = new Ebb(null, null);
        Foe axe = foe("axe", 7, 60, AXE, 8);
        assertTrue(ebb.yields(Ebb.YIELD_SECONDS, axe, 7, 2.5));
        assertFalse(ebb.yields(0.1f, axe, 7, 2.5));
        ebb.reset();
        assertFalse(ebb.yields(0.1f, axe, 2, 2.5));
        assertTrue(ebb.yields(0.1f, axe, 7, 2.5));
    }

    @Test
    void killsTheWeakOneOfAPairFirst() {
        Foe weak = foe("weak", 3, 15, AXE, 8);
        assertSame(weak, Strategy.choose(means(105, 0, false), List.of(foe("strong", 3, 103, AXE, 8), weak), null).target());
    }

    @Test
    void leavesAloneWhatDoesNotHunt() {
        Foe sleeper = new Foe(new Ref<>(null), "sleeper", new Vector3d(), 8, 200, 200, AXE, false, 8);
        assertNull(Strategy.choose(means(105, 0, false), List.of(sleeper), null));
    }

    @Test
    void keepsItsPlanWhileNothingBetterShows() {
        List<Foe> pair = List.of(foe("a", 6, 60, AXE, 8), foe("b", 6.2, 58, AXE, 8));
        Strategy.Plan first = Strategy.choose(means(105, 0, false), pair, null);
        Foe other = pair.get(first.target() == pair.get(0) ? 1 : 0);
        Strategy.Plan forced = new Strategy.Plan(first.manner(), other, first.harm(), true);
        assertSame(other, Strategy.choose(means(105, 0, false), pair, forced).target());
        assertFalse(first.harm() <= 0);
    }
}
