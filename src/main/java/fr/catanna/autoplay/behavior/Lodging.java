package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Chests;
import fr.catanna.autoplay.items.Homeland;
import fr.catanna.autoplay.items.Thrift;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayDeque;
import java.util.Deque;
import org.joml.RoundingMode;
import org.joml.Vector3i;

final class Lodging {
    private static final long REST_NANOS = 30_000_000_000L;

    private final Kit kit;
    private final Chests chests;
    private final Disposal disposal;
    private final Deque<Thrift.Holding> spare = new ArrayDeque<>();
    private long nextAt = System.nanoTime();

    Lodging(Kit kit, Chests chests, Disposal disposal) {
        this.kit = kit;
        this.chests = chests;
        this.disposal = disposal;
    }

    Vector3i chest(Self self) {
        if (System.nanoTime() < nextAt) {
            return null;
        }
        nextAt = System.nanoTime() + REST_NANOS;
        if (kit.shared().behest().pending()
            || !kit.records().deed().home(new Vector3i(self.position(), RoundingMode.FLOOR))) {
            return null;
        }
        Vector3i place = chests.roomy(self);
        if (place == null || !chests.lodge(place)) {
            return null;
        }
        Sorting.sort(kit, self, chests.depot(place), true, false, spare, disposal);
        disposal.clear();
        return spare.stream().anyMatch(holding -> holding.worth() == Thrift.Worth.TREASURE
            || Homeland.treasured(holding.item())) ? place : null;
    }
}
