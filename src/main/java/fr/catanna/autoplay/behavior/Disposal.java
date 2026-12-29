package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.items.Cargo;
import fr.catanna.autoplay.items.Thrift;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayDeque;
import java.util.Deque;

final class Disposal {
    private static final float TURN_SECONDS = 0.8f;
    private static final float THROW_SECONDS = 0.25f;
    private static final int THROW_REACH = 6;
    private static final int[][] WAYS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    private final Kit kit;
    private final Litter litter;
    private final Deque<Thrift.Holding> trash = new ArrayDeque<>();
    private float untilThrow;
    private int wayX;
    private int wayZ;

    Disposal(Kit kit, Litter litter) {
        this.kit = kit;
        this.litter = litter;
    }

    void add(Thrift.Holding holding) {
        trash.add(holding);
    }

    boolean pending() {
        return !trash.isEmpty();
    }

    void clear() {
        trash.clear();
    }

    void begin(Self self) {
        untilThrow = TURN_SECONDS;
        int x = (int) Math.floor(self.position().x());
        int y = (int) Math.floor(self.position().y() + 0.2) + 1;
        int z = (int) Math.floor(self.position().z());
        int longest = -1;
        for (int[] way : WAYS) {
            int reach = 0;
            while (reach < THROW_REACH
                && kit.legs().terrain().at(x + way[0] * (reach + 1), y, z + way[1] * (reach + 1)).enterable()) {
                reach++;
            }
            if (reach > longest + (behind(self, way) ? 0 : 1)) {
                longest = reach;
                wayX = way[0];
                wayZ = way[1];
            }
        }
    }

    private static boolean behind(Self self, int[] way) {
        double yaw = self.player().getTransform().getRotation().yaw();
        return -Math.sin(yaw) * way[0] - Math.cos(yaw) * way[1] < 0;
    }

    void act(float delta, Self self) {
        kit.legs().stop();
        kit.legs().rest(self);
        kit.legs().face(self, self.position().x() + wayX * THROW_REACH, self.position().y() + Self.EYE_HEIGHT,
            self.position().z() + wayZ * THROW_REACH);
        untilThrow -= delta;
        if (untilThrow > 0) {
            return;
        }
        untilThrow = THROW_SECONDS;
        Thrift.Holding rubbish = trash.poll();
        if (Cargo.discard(self, rubbish)) {
            litter.add(rubbish.item(), self.position());
        }
    }
}
