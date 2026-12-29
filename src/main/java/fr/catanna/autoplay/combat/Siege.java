package fr.catanna.autoplay.combat;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.world.Terrain;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.joml.Vector3dc;

public final class Siege {
    static final float IDLE_SECONDS = 3;
    static final float AIMING_SECONDS = 6;
    private static final double GAIN = 0.5;
    private static final double CONTACT = 3.5;
    private static final int WIDEST = 8;

    private static final class Watch {
        private double closest = Double.POSITIVE_INFINITY;
        private float idle;
    }

    private final Map<Ref<EntityStore>, Watch> watches = new HashMap<>();

    public List<Foe> engaged(float delta, List<Foe> foes, Predicate<Foe> visible) {
        watches.keySet().removeIf(ref -> foes.stream().noneMatch(foe -> foe.ref() == ref));
        return foes.stream().filter(foe -> comes(delta, foe, visible)).toList();
    }

    private boolean comes(float delta, Foe foe, Predicate<Foe> visible) {
        Watch watch = watches.computeIfAbsent(foe.ref(), ref -> new Watch());
        if (foe.distance() < watch.closest - GAIN || foe.distance() < CONTACT || foe.striking()) {
            watch.closest = Math.min(watch.closest, foe.distance());
            watch.idle = 0;
        } else {
            watch.idle += delta;
        }
        return watch.idle < (foe.rushes() || !visible.test(foe) ? IDLE_SECONDS : AIMING_SECONDS);
    }

    public static int front(Terrain terrain, Vector3dc own) {
        int x = (int) Math.floor(own.x());
        int y = (int) Math.floor(own.y() + 0.2);
        int z = (int) Math.floor(own.z());
        int open = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if ((dx != 0 || dz != 0) && (terrain.standable(x + dx, y, z + dz)
                    || terrain.standable(x + dx, y + 1, z + dz) || terrain.standable(x + dx, y - 1, z + dz))) {
                    open++;
                }
            }
        }
        return Math.clamp(Math.ceilDiv(open, 2), 1, WIDEST / 2);
    }
}
