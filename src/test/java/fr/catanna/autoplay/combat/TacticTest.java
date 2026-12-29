package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.combat.Tactic.Move;
import java.util.List;
import java.util.Set;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.junit.jupiter.api.Test;

class TacticTest {
    private static final Vector3dc CENTER = new Vector3d(176.5, 95, -379.5);

    private static Titan titan(Phase phase, Set<Omen> omens, Vector3dc place, Vector3dc... barrels) {
        return new Titan(new Foe(null, "boss", place, 0, 5000, 5000, new Bite(45, 3), true), phase, omens, 1, 0, false,
            List.of(barrels));
    }

    private static Vector3dc spot(double angle, double radius) {
        return new Vector3d(CENTER.x() + Math.cos(Math.toRadians(angle)) * radius, 95,
            CENTER.z() + Math.sin(Math.toRadians(angle)) * radius);
    }

    private static double angle(Tactic.Order order) {
        return Math.toDegrees(Math.atan2(order.z() - CENTER.z(), order.x() - CENTER.x()));
    }

    @Test
    void rolesNameThePhases() {
        assertSame(Phase.PUMMEL, Phase.of("Goblin_Gobliterator_Phase1_HM"));
        assertSame(Phase.SHIFT, Phase.of("Goblin_Gobliterator_SawTransition"));
        assertSame(Phase.SAWS, Phase.of("Goblin_Gobliterator_Phase2"));
        assertSame(Phase.SHIFT, Phase.of("Goblin_Gobliterator_Transition_Phase3"));
        assertSame(Phase.FURNACE, Phase.of("Goblin_Gobliterator_Phase3"));
        assertNull(Phase.of("Goblin_Gobliterator_Bottom_Phase3"));
        assertNull(Phase.of("Goblin_Gobliterator_Explosive_Barrel"));
        assertNull(Phase.of("Goblin_Scrapper"));
    }

    @Test
    void firstPhaseMixesBowAndBlade() {
        Titan boss = titan(Phase.PUMMEL, Set.of(), CENTER);
        assertSame(Move.SHOOT, Tactic.choose(boss, spot(0, 12), true, 1).move());
        assertSame(Move.DUEL, Tactic.choose(boss, spot(0, 3), true, 1).move());
        assertSame(Move.DUEL, Tactic.choose(boss, spot(0, 12), false, 1).move());
    }

    @Test
    void transformationIsWatchedFromAfar() {
        Titan boss = titan(Phase.SHIFT, Set.of(), CENTER);
        assertSame(Move.STEER, Tactic.choose(boss, spot(0, 5), true, 1).move());
        assertSame(Move.REST, Tactic.choose(boss, spot(0, 16), true, 1).move());
    }

    @Test
    void woundedFighterBacksOffThenEats() {
        Titan boss = titan(Phase.SAWS, Set.of(), CENTER);
        assertSame(Move.STEER, Tactic.choose(boss, spot(0, 4), true, 0.3).move());
        assertSame(Move.REST, Tactic.choose(boss, spot(0, 15), true, 0.3).move());
    }

    @Test
    void deadlyBlastIsLeftByTheNearestSide() {
        Titan boss = titan(Phase.FURNACE, Set.of(Omen.BLAST), CENTER);
        Tactic.Order order = Tactic.choose(boss, spot(30, 10), true, 1);
        assertSame(Move.STEER, order.move());
        assertTrue(angle(order) > 60 && angle(order) < 90, "angle " + angle(order));
        assertTrue(angle(Tactic.choose(boss, spot(-30, 10), true, 1)) < -60);
        assertSame(Move.SHOOT, Tactic.choose(boss, spot(120, 10), true, 1).move());
    }

    @Test
    void flameArmsAreFollowedBetweenTwoBeams() {
        Titan boss = titan(Phase.FURNACE, Set.of(Omen.SWEEP), CENTER);
        assertEquals(45, angle(Tactic.choose(boss, spot(10, 9), true, 1)), 0.01);
        assertEquals(-135, angle(Tactic.choose(boss, spot(-100, 9), true, 1)), 0.01);
        assertSame(Move.SHOOT, Tactic.choose(boss, spot(45, 9), true, 1).move());
    }

    @Test
    void chargingBossIsLuredBehindABarrel() {
        Vector3dc barrel = spot(90, 12);
        Tactic.Order order = Tactic.choose(titan(Phase.SAWS, Set.of(Omen.CHARGE), CENTER, barrel), spot(0, 10), true, 1);
        assertSame(Move.STEER, order.move());
        assertEquals(barrel.x(), order.x(), 0.01);
        assertEquals(barrel.z() + 6, order.z(), 0.01);
    }

    @Test
    void everyOrderStaysInsideTheArena() {
        for (Phase phase : List.of(Phase.PUMMEL, Phase.SAWS, Phase.FURNACE, Phase.SHIFT)) {
            for (Omen omen : Omen.values()) {
                for (int angle = 0; angle < 360; angle += 15) {
                    for (double radius = 1; radius < 21; radius += 4) {
                        Tactic.Order order =
                            Tactic.choose(titan(phase, Set.of(omen), spot(200, 8)), spot(angle, radius), true, 0.3);
                        assertTrue(order.move() != Move.STEER
                            || Math.hypot(order.x() - CENTER.x(), order.z() - CENTER.z()) < 21.01);
                    }
                }
            }
        }
    }

    @Test
    void stationaryFurnaceIsShotFromOutsideItsAntiMeleeZone() {
        Titan boss = titan(Phase.FURNACE, Set.of(), CENTER);
        assertSame(Move.STEER, Tactic.choose(boss, spot(0, 4), true, 1).move());
        assertSame(Move.SHOOT, Tactic.choose(boss, spot(0, 12), true, 1).move());
    }
}
