package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Cargo;
import fr.catanna.autoplay.items.Chests;
import fr.catanna.autoplay.world.Chronicle;
import fr.catanna.autoplay.world.Hoard;
import fr.catanna.autoplay.world.Self;
import java.util.HashMap;
import java.util.Map;
import org.joml.Vector3i;

final class Strays implements Behavior {
    private static final double CAMP = 24;
    private static final double LEFT = 12;
    private static final double NEARBY = 56;
    private static final double COUNTRY = 1000;
    private static final float LOOK_SECONDS = 1;
    private static final int ROOM = 8;
    private static final long REST_NANOS = 600_000_000_000L;

    private final Kit kit;
    private final Workshop workshop;
    private final Removal removal;
    private final Map<Vector3i, Long> tried = new HashMap<>();
    private final Map<Vector3i, Long> visited = new HashMap<>();
    private Vector3i last;
    private float untilLook;

    Strays(Kit kit, Workshop workshop, Chests chests) {
        this.kit = kit;
        this.workshop = workshop;
        removal = new Removal(kit, chests);
    }

    boolean tidy(Self self) {
        return clear(self, 0, CAMP);
    }

    Vector3i camp(Self self) {
        Vector3i stray = Cargo.free(self) < ROOM ? null : nearest(self, NEARBY, COUNTRY, Integer.MAX_VALUE);
        if (stray != null) {
            visited.put(stray, System.nanoTime());
        }
        return stray;
    }

    @Override
    public boolean act(float delta, Self self) {
        if (removal.busy()) {
            boolean working = removal.advance(delta, self);
            if (!working && !removal.stands(last)) {
                tried.remove(last);
            }
            return working;
        }
        untilLook -= delta;
        if (untilLook > 0 || !self.settled()) {
            return false;
        }
        untilLook = LOOK_SECONDS;
        return clear(self, LEFT, NEARBY);
    }

    @Override
    public void interrupt() {
        if (removal.busy()) {
            tried.remove(last);
        }
        removal.interrupt();
    }

    private boolean clear(Self self, double least, double most) {
        Vector3i stray = nearest(self, least, most, Math.max(0, Cargo.free(self) - ROOM));
        if (stray == null || !removal.begin(self, stray)) {
            return false;
        }
        last = stray;
        tried.put(stray, System.nanoTime());
        return true;
    }

    static boolean fits(Hoard.Store store, int room) {
        return store == null || store.goods().size() <= room;
    }

    private Vector3i nearest(Self self, double least, double most, int room) {
        long now = System.nanoTime();
        Chronicle records = kit.records();
        Vector3i best = null;
        double closest = most;
        for (String kind : records.kinds()) {
            if (!Chronicle.settlement(kind) || kind.equals(Farming.FIELD)) {
                continue;
            }
            for (Vector3i place : records.places(kind)) {
                double distance = self.position().distance(place.x, place.y, place.z);
                Long last = (least >= NEARBY ? visited : tried).get(place);
                if (distance >= least && distance <= closest && fits(records.hoard().at(place), room) && !records.based(place) && !workshop.fires(place)
                    && (last == null || now - last > REST_NANOS) && (distance > NEARBY || removal.stands(place))) {
                    best = place;
                    closest = distance;
                }
            }
        }
        return best;
    }
}
