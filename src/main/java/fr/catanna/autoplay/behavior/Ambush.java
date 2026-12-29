package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.combat.Foe;
import fr.catanna.autoplay.motion.PathFinder;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import org.joml.Vector3dc;

final class Ambush {
    static final double NEAREST = 17;
    static final double FARTHEST = 25;

    private static final double COMPANY = 10;
    private static final double CROWD_COST = 20;
    private static final double CHEST = 0.7;

    private Ambush() {}

    static Foe pick(List<Foe> seen) {
        Foe best = null;
        double least = Double.POSITIVE_INFINITY;
        for (Foe foe : seen) {
            long company = seen.stream().filter(other -> other != foe
                && other.position().distance(foe.position()) < COMPANY).count();
            double cost = foe.distance() + company * CROWD_COST;
            if (cost < least) {
                least = cost;
                best = foe;
            }
        }
        return best;
    }

    static boolean suits(Terrain terrain, double x, double y, double z, Foe target, List<Foe> seen) {
        double distance = target.position().distance(x, y, z);
        if (distance < NEAREST || distance > FARTHEST) {
            return false;
        }
        for (Foe foe : seen) {
            if (foe.position().distance(x, y, z) < NEAREST) {
                return false;
            }
        }
        Vector3dc place = target.position();
        return terrain.visible(x, y + Self.EYE_HEIGHT, z, (int) Math.floor(place.x()),
            (int) Math.floor(place.y() + CHEST), (int) Math.floor(place.z()));
    }

    static boolean suits(Terrain terrain, PathFinder.Step step, Foe target, List<Foe> seen) {
        return suits(terrain, step.x() + 0.5, step.y(), step.z() + 0.5, target, seen);
    }
}
