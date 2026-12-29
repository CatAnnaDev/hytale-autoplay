package fr.catanna.autoplay.combat;

import java.util.Set;
import org.joml.Vector3d;
import org.joml.Vector3dc;

public final class Tactic {
    public enum Move { DUEL, SHOOT, STEER, REST }

    public record Order(Move move, double x, double z) {
        static Order of(Move move) {
            return new Order(move, 0, 0);
        }

        static Order to(Vector3dc place) {
            return new Order(Move.STEER, place.x(), place.z());
        }
    }

    private static final double WOUNDED = 0.45;
    private static final double ALOOF = 14;
    private static final double BREATHING = 10;
    private static final double SHOOTING = 7;
    private static final double BLAST_REACH = 26;
    private static final double BLAST_ARC = Math.toRadians(60);
    private static final double FLANK_ARC = Math.toRadians(80);
    private static final double BEAMS = Math.PI / 2;
    private static final double BEAM_SLACK = Math.toRadians(12);
    private static final double INNER = 7.5;
    private static final double OUTER = 11;
    private static final double RING = 10;
    private static final double BEHIND_BARREL = 6;
    private static final double BARREL_GAP = 5;
    private static final double EVASION = Math.toRadians(40);

    private Tactic() {}

    public static Order choose(Titan titan, Vector3dc self, boolean armed, double vigor) {
        Vector3dc boss = titan.foe().position();
        Set<Omen> omens = titan.omens();
        double distance = Math.hypot(self.x() - boss.x(), self.z() - boss.z());
        Arena arena = Arena.of(titan.phase());
        if (omens.contains(Omen.BLAST)) {
            return flank(titan, self, arena, distance, armed);
        }
        if (omens.contains(Omen.SWEEP)) {
            return orbit(titan, self, arena, distance, armed);
        }
        if (omens.contains(Omen.BREAKDOWN) && vigor >= WOUNDED) {
            return titan.phase() == Phase.FURNACE ? ranged(boss, self, arena, distance, armed) : Order.of(Move.DUEL);
        }
        if (omens.contains(Omen.RAMPAGE) || omens.contains(Omen.CHARGE)) {
            return evade(titan, self, arena);
        }
        if (vigor < WOUNDED) {
            return distance < BREATHING ? withdraw(boss, self, arena, distance) : Order.of(Move.REST);
        }
        return switch (titan.phase()) {
            case SHIFT -> distance < ALOOF ? withdraw(boss, self, arena, distance) : Order.of(Move.REST);
            case FURNACE -> ranged(boss, self, arena, distance, armed);
            case PUMMEL, SAWS, GLUTTON, FEAST -> omens.contains(Omen.SHIELD)
                ? distance < ALOOF ? withdraw(boss, self, arena, distance) : Order.of(Move.REST)
                : Order.of(armed && distance > SHOOTING ? Move.SHOOT : Move.DUEL);
        };
    }

    private static Order ranged(Vector3dc boss, Vector3dc self, Arena arena, double distance, boolean armed) {
        if (!armed) {
            return Order.of(Move.DUEL);
        }
        return distance < INNER ? Order.to(around(boss, arena, bearing(boss, self), RING)) : Order.of(Move.SHOOT);
    }

    private static Order flank(Titan titan, Vector3dc self, Arena arena, double distance, boolean armed) {
        Vector3dc boss = titan.foe().position();
        double front = Math.atan2(titan.facingZ(), titan.facingX());
        double offset = turn(bearing(boss, self) - front);
        if (distance > BLAST_REACH || Math.abs(offset) > BLAST_ARC) {
            return Order.of(armed ? Move.SHOOT : Move.REST);
        }
        double side = offset >= 0 ? 1 : -1;
        double step = Math.min(FLANK_ARC, Math.abs(offset) + EVASION);
        return Order.to(around(boss, arena, front + side * step, Math.clamp(distance, INNER, OUTER)));
    }

    private static Order orbit(Titan titan, Vector3dc self, Arena arena, double distance, boolean armed) {
        Vector3dc boss = titan.foe().position();
        double front = Math.atan2(titan.facingZ(), titan.facingX());
        double here = bearing(boss, self);
        double offset = turn(here - front);
        double gap = Math.floor(offset / BEAMS) * BEAMS + BEAMS / 2;
        if (Math.abs(offset - gap) < BEAM_SLACK && distance >= INNER && distance <= OUTER + 1) {
            return Order.of(armed ? Move.SHOOT : Move.REST);
        }
        return Order.to(around(boss, arena, front + gap, Math.clamp(distance, INNER, OUTER)));
    }

    private static Order evade(Titan titan, Vector3dc self, Arena arena) {
        Vector3dc boss = titan.foe().position();
        Vector3dc bait = null;
        double least = Double.POSITIVE_INFINITY;
        for (Vector3dc barrel : titan.barrels()) {
            double reach = Math.hypot(barrel.x() - self.x(), barrel.z() - self.z());
            if (reach < least && Math.hypot(barrel.x() - boss.x(), barrel.z() - boss.z()) > BARREL_GAP) {
                least = reach;
                bait = barrel;
            }
        }
        if (bait != null) {
            double line = bearing(boss, bait);
            return Order.to(arena.clamp(
                bait.x() + Math.cos(line) * BEHIND_BARREL, bait.z() + Math.sin(line) * BEHIND_BARREL));
        }
        double spot = Math.atan2(self.z() - arena.z(), self.x() - arena.x());
        double chaser = Math.atan2(boss.z() - arena.z(), boss.x() - arena.x());
        double side = turn(spot - chaser) >= 0 ? 1 : -1;
        return Order.to(new Vector3d(arena.x() + Math.cos(spot + side * EVASION) * arena.radius(), 0,
            arena.z() + Math.sin(spot + side * EVASION) * arena.radius()));
    }

    private static Order withdraw(Vector3dc boss, Vector3dc self, Arena arena, double distance) {
        Vector3dc remedy = arena.remedy();
        if (remedy != null && Math.hypot(remedy.x() - boss.x(), remedy.z() - boss.z()) > BREATHING) {
            return Order.to(remedy);
        }
        Vector3d back = around(boss, arena, bearing(boss, self), ALOOF + 2);
        return Math.hypot(back.x - boss.x(), back.z - boss.z()) > distance + 1 ? Order.to(back)
            : Order.to(arena.clamp(2 * arena.x() - boss.x(), 2 * arena.z() - boss.z()));
    }

    private static Vector3d around(Vector3dc boss, Arena arena, double angle, double radius) {
        return arena.clamp(boss.x() + Math.cos(angle) * radius, boss.z() + Math.sin(angle) * radius);
    }

    private static double bearing(Vector3dc from, Vector3dc to) {
        return Math.atan2(to.z() - from.z(), to.x() - from.x());
    }

    static double turn(double angle) {
        return Math.IEEEremainder(angle, 2 * Math.PI);
    }
}
