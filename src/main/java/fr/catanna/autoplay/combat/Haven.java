package fr.catanna.autoplay.combat;

import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3dc;

public final class Haven {
    private static final int RANGE = 7;
    private static final int LEVELS = 2;
    private static final double CONTACT = 5;
    private static final double CHEST = 0.8;
    private static final double MUZZLE = 1.4;
    private static final float PATIENCE_SECONDS = 5;
    private static final float REST_SECONDS = 8;

    private final Navigation legs;
    private float waiting;
    private float resting;
    private boolean headed;

    Haven(Navigation legs) {
        this.legs = legs;
    }

    void reset() {
        waiting = 0;
        resting = 0;
        headed = false;
    }

    static boolean calm(List<Foe> foes) {
        return foes.stream().noneMatch(foe -> foe.hunting() && foe.distance() < CONTACT)
            && foes.stream().anyMatch(foe -> foe.hunting() && foe.bite().flies(foe.distance()));
    }

    public static boolean near(Terrain terrain, Vector3dc own, List<Foe> foes) {
        List<Vector3dc> shooters = shooters(foes);
        return !shooters.isEmpty() && (hidden(terrain, own, shooters) || offered(terrain, own, shooters));
    }

    public static List<Vector3dc> shooters(List<Foe> foes) {
        return foes.stream().filter(foe -> foe.hunting() && foe.bite().flies(foe.distance())).map(Foe::position).toList();
    }

    public static List<Foe> lured(Terrain terrain, Vector3dc spot, List<Foe> foes) {
        return foes.stream().filter(foe -> !foe.hunting() || !foe.bite().flies(foe.distance())
            || !hidden(terrain, spot, List.of(foe.position()))).toList();
    }

    public static boolean hidden(Terrain terrain, Vector3dc spot, List<Vector3dc> shooters) {
        Vector3d chest = new Vector3d(spot).add(0, CHEST, 0);
        for (Vector3dc shooter : shooters) {
            if (terrain.flies(new Vector3d(shooter).add(0, MUZZLE, 0), chest)) {
                return false;
            }
        }
        return true;
    }

    static boolean offered(Terrain terrain, Vector3dc own, List<Vector3dc> shooters) {
        int x = (int) Math.floor(own.x());
        int y = (int) Math.floor(own.y() + 0.2);
        int z = (int) Math.floor(own.z());
        for (int dx = -RANGE; dx <= RANGE; dx++) {
            for (int dz = -RANGE; dz <= RANGE; dz++) {
                for (int dy = -LEVELS; dy <= LEVELS; dy++) {
                    if (terrain.standable(x + dx, y + dy, z + dz)
                        && hidden(terrain, new Vector3d(x + dx + 0.5, y + dy, z + dz + 0.5), shooters)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    boolean shelter(float delta, Self self, List<Foe> foes) {
        resting -= delta;
        if (resting > 0 || !calm(foes)) {
            headed = false;
            return false;
        }
        waiting += delta;
        if (waiting > PATIENCE_SECONDS) {
            return give();
        }
        Terrain terrain = legs.terrain();
        List<Vector3dc> shooters = shooters(foes);
        if (hidden(terrain, self.position(), shooters)) {
            headed = false;
            legs.stop();
            legs.rest(self);
            return true;
        }
        if (!headed || legs.arrived()) {
            Vector3d from = new Vector3d(self.position());
            headed = offered(terrain, from, shooters) && legs.reach(from, step -> from.distanceSquared(
                step.x() + 0.5, step.y(), step.z() + 0.5) <= RANGE * RANGE
                && hidden(terrain, new Vector3d(step.x() + 0.5, step.y(), step.z() + 0.5), shooters));
            if (!headed) {
                return give();
            }
        }
        legs.go(delta, self);
        return true;
    }

    private boolean give() {
        waiting = 0;
        resting = REST_SECONDS;
        headed = false;
        return false;
    }
}
