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
    private static final double COUNTRY = 350;
    private static final int ROOM = 8;
    private static final long REST_NANOS = 600_000_000_000L;

    private final Kit kit;
    private final Workshop workshop;
    private final Removal removal;
    private final Map<Vector3i, Long> tried = new HashMap<>();

    Strays(Kit kit, Workshop workshop, Chests chests) {
        this.kit = kit;
        this.workshop = workshop;
        removal = new Removal(kit, chests);
    }

    boolean tidy(Self self) {
        return clear(self, CAMP, Cargo.free(self) - ROOM);
    }

    boolean visit(Self self) {
        return Cargo.free(self) >= ROOM && clear(self, COUNTRY, Integer.MAX_VALUE);
    }

    @Override
    public boolean act(float delta, Self self) {
        return removal.busy() && removal.advance(delta, self);
    }

    @Override
    public void interrupt() {
        removal.interrupt();
    }

    private boolean clear(Self self, double range, int room) {
        Vector3i stray = nearest(self, range, room);
        if (stray == null || !removal.begin(self, stray)) {
            return false;
        }
        tried.put(stray, System.nanoTime());
        return true;
    }

    static boolean fits(Hoard.Store store, int room) {
        return store == null || store.goods().size() <= room;
    }

    private Vector3i nearest(Self self, double range, int room) {
        long now = System.nanoTime();
        Chronicle records = kit.records();
        Vector3i best = null;
        double closest = range;
        for (String kind : records.kinds()) {
            if (!Chronicle.settlement(kind) || kind.equals(Farming.FIELD)) {
                continue;
            }
            for (Vector3i place : records.places(kind)) {
                double distance = self.position().distance(place.x, place.y, place.z);
                Long last = tried.get(place);
                if (distance <= closest && fits(records.hoard().at(place), room) && !records.based(place) && !workshop.fires(place)
                    && (last == null || now - last > REST_NANOS) && (distance > CAMP || removal.stands(place))) {
                    best = place;
                    closest = distance;
                }
            }
        }
        return best;
    }
}
