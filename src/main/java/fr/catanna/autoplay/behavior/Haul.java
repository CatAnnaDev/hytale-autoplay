package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Cargo;
import fr.catanna.autoplay.items.Chests;
import fr.catanna.autoplay.items.Step;
import fr.catanna.autoplay.motion.Itinerary;
import fr.catanna.autoplay.world.Self;
import java.util.List;
import org.joml.Vector3i;

final class Haul {
    private static final long RETRY_NANOS = 120_000_000_000L;

    private final Kit kit;
    private final Stowage stowage;
    private final Voyage voyage;
    private long unloadAt = System.nanoTime();

    Haul(Kit kit, Stowage stowage, Voyage voyage) {
        this.kit = kit;
        this.stowage = stowage;
        this.voyage = voyage;
    }

    boolean fetch(Self self, List<Step.Gather> lacking) {
        if (stowage.fetch(self, lacking)) {
            return true;
        }
        for (Step.Gather order : lacking) {
            Vector3i vault = stowage.chests().vault(self, order.material());
            if (vault != null && remote(self, vault)) {
                return travel(self, vault, "Va chercher a la base " + Progression.name(order.material()));
            }
        }
        return false;
    }

    boolean unload(Self self) {
        if (Cargo.free(self) > 0 || System.nanoTime() < unloadAt || kit.shared().behest().pending()) {
            return false;
        }
        unloadAt = System.nanoTime() + RETRY_NANOS;
        Vector3i refuge = stowage.chests().refuge(self);
        return refuge != null && remote(self, refuge) && travel(self, refuge, "Sac plein, rentre vider a la base");
    }

    private static boolean remote(Self self, Vector3i place) {
        return self.position().distance(place.x, place.y, place.z) > Chests.PRECIOUS_RANGE;
    }

    private boolean travel(Self self, Vector3i place, String thought) {
        voyage.travel(self, new Itinerary.Waypoint(place.x, place.z), "la base");
        kit.voice().say(self, thought);
        return true;
    }
}
