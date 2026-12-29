package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageCause;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageSystems.ArmorDamageReduction.ArmorResistanceModifiers;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class SkirmishTest {
    private static final double IRON_DAGGERS = 40.4;
    private static final Bite ORB = Bite.of(new Shot(25, 2.5, 1, 30, 0));

    private static Foe foe(double distance, float health, Bite bite) {
        return new Foe(new Ref<>(null), "test", new Vector3d(), distance, health, health, bite, true);
    }

    @Test
    void daggersFinishNearbyArchersAndTheCrossbowTheFarOnes() {
        assertFalse(Archery.quicker(4.4, 61, 10, IRON_DAGGERS, false));
        assertTrue(Archery.quicker(4.4, 61, 22, IRON_DAGGERS, false));
        assertFalse(Archery.quicker(5.75, 61, 22, IRON_DAGGERS, false));
        assertTrue(Archery.quicker(5.75, 61, 22, IRON_DAGGERS, true));
    }

    @Test
    void refusesTheMagesTheArmorCannotTake() {
        List<Foe> three = Collections.nCopies(3, foe(12, 49, ORB));
        List<Foe> armored = Collections.nCopies(3, foe(12, 49, ORB.through(0.75, 0.75)));
        assertFalse(Instinct.winnable(125, IRON_DAGGERS, three));
        assertTrue(Instinct.winnable(125, IRON_DAGGERS, three.subList(0, 1)));
        assertEquals(0.75, Instinct.harm(IRON_DAGGERS, armored, 99) / Instinct.harm(IRON_DAGGERS, three, 99), 1e-9);
    }

    @Test
    void countsTheWalkToAShooter() {
        assertTrue(Instinct.harm(IRON_DAGGERS, List.of(foe(15, 49, ORB)), 99)
            > Instinct.harm(IRON_DAGGERS, List.of(foe(3, 49, ORB)), 99));
    }

    @Test
    void killsTheMageBeforeTheEquallyCloseGuard() {
        Foe mage = foe(4, 49, ORB);
        Foe guard = foe(4, 61, new Bite(10, 2));
        assertSame(mage, Triage.choose(List.of(guard, mage), null, IRON_DAGGERS));
        Foe distant = foe(25, 49, ORB);
        assertSame(guard, Triage.choose(List.of(distant, guard), null, IRON_DAGGERS));
    }

    @Test
    void loadsSixThenFiresWithoutPause() {
        Magazine magazine = new Magazine();
        int loads = 0;
        int shots = 0;
        double clock = 0;
        while (shots < 6 && clock < 10) {
            clock += 0.01;
            Magazine.Act act = magazine.tick(0.01f, 20, Double.POSITIVE_INFINITY);
            loads += act == Magazine.Act.LOAD ? 1 : 0;
            if (act == Magazine.Act.FIRE) {
                shots++;
                magazine.fired();
            }
        }
        assertEquals(6, loads);
        assertEquals(0.8 + 6 * 0.3 + 5 * 0.3, clock, 0.15);
        assertFalse(magazine.busy());
    }

    @Test
    void aDodgeNeverWastesTheLoadedBolts() {
        Magazine magazine = new Magazine();
        int shots = 0;
        for (int tick = 1; tick <= 1000; tick++) {
            if (tick % 180 == 0) {
                magazine.pause();
            }
            if (magazine.tick(0.01f, 20, Double.POSITIVE_INFINITY) == Magazine.Act.FIRE) {
                shots++;
                magazine.fired();
            }
        }
        assertTrue(shots >= 8, "only " + shots);
    }

    @Test
    void aWeaponThatNeverFiresIsPutAsideForAWhile() {
        Misfire misfire = new Misfire();
        long now = 0;
        for (int tick = 0; tick < 70; tick++) {
            misfire.pass(0.1f, false, now += 100_000_000L);
        }
        assertFalse(misfire.jammed(now));
        misfire.pass(0.1f, true, now += 100_000_000L);
        for (int tick = 0; tick < 82; tick++) {
            misfire.pass(0.1f, false, now += 100_000_000L);
        }
        assertTrue(misfire.jammed(now));
        assertFalse(misfire.jammed(now + Misfire.REST_NANOS));
    }

    @Test
    void aimsAtTheHeadOnlyWhenItHoldsStill() {
        assertEquals(1.6, Marksman.height(1.6, 0, 1, 10, Marksman.CHEST));
        assertEquals(Marksman.CHEST, Marksman.height(1.6, 0, 5, 10, Marksman.CHEST));
        assertEquals(Marksman.CHEST, Marksman.height(1.6, 0, 1, 25, Marksman.CHEST));
        assertEquals(Marksman.CHEST, Marksman.height(1.6, 0.8, 1, 10, Marksman.CHEST));
    }

    @Test
    void addsUpTheArmorOfACauseAndItsParent() {
        DamageCause physical = new DamageCause();
        DamageCause blade = new DamageCause();
        ArmorResistanceModifiers own = new ArmorResistanceModifiers();
        own.flatModifier = 10;
        own.inheritedParentId = physical;
        ArmorResistanceModifiers parent = new ArmorResistanceModifiers();
        parent.multiplierModifier = 0.25f;
        assertEquals(0.675, Plating.passed(Map.of(blade, own, physical, parent), blade), 1e-6);
        assertEquals(1, Plating.passed(Map.of(), blade));
    }
}
