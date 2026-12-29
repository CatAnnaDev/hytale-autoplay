package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.world.Self;
import java.util.List;
import org.joml.Vector3i;

final class Rounds {
    record Visit(String station, Vector3i site, Kiln.Firing firing) {}

    private static final List<String> OVENS = List.of("Furnace", "Tannery");
    private static final double RANGE = 160;
    private static final double DEPTH = 16;
    private static final double DETOUR = 24;
    private static final long RETURN_NANOS = 30_000_000_000L;
    private static final long BUSY_NANOS = 150_000_000_000L;

    private final Kit kit;
    private final Kiln kiln;
    private boolean rekindled;
    private long returnAt = System.nanoTime();

    Rounds(Kit kit, Kiln kiln) {
        this.kit = kit;
        this.kiln = kiln;
    }

    Visit next(Self self) {
        if (!rekindled) {
            rekindled = true;
            Embers.rekindle(kit, kiln);
        }
        long now = System.nanoTime();
        boolean hurried = kit.shared().behest().pending();
        long ordered = kit.shared().behest().placedAt();
        Kiln.Firing firing = kiln.take(self.position(), now, visit -> !hurried
            || visit.readyAt() - ordered >= 0 || strays(self, visit.site()) <= DETOUR);
        if (firing != null) {
            return new Visit(firing.formula().station(), firing.site(), firing);
        }
        if (now < returnAt) {
            return null;
        }
        returnAt = now + RETURN_NANOS;
        for (String station : OVENS) {
            Vector3i oven = kit.stations().laden(self, station, place -> !kiln.holds(place)
                && Math.abs(place.y - self.position().y()) <= DEPTH
                && strays(self, place) <= (hurried ? DETOUR : RANGE));
            if (oven != null) {
                return new Visit(station, oven, null);
            }
        }
        return null;
    }

    private static double strays(Self self, Vector3i place) {
        return self.position().distance(place.x, place.y, place.z);
    }

    void postpone() {
        returnAt = System.nanoTime() + BUSY_NANOS;
    }
}
