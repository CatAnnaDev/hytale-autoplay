package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Cargo;
import fr.catanna.autoplay.items.Chests;
import fr.catanna.autoplay.items.Step;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import org.joml.Vector3i;

final class Orders {
    private final Kit kit;
    private final Chests chests;
    private final List<Step.Gather> pending = new ArrayList<>();

    Orders(Kit kit, Chests chests) {
        this.kit = kit;
        this.chests = chests;
    }

    void set(List<Step.Gather> wanted) {
        pending.clear();
        pending.addAll(wanted);
    }

    void clear() {
        pending.clear();
    }

    boolean isEmpty() {
        return pending.isEmpty();
    }

    boolean next(Self self, Predicate<Vector3i> approach) {
        while (!pending.isEmpty()) {
            Vector3i place = chests.holding(self, pending.getLast().material());
            if (place != null && approach.test(place)) {
                return true;
            }
            pending.removeLast();
        }
        return false;
    }

    void serve(Self self, Vector3i place) {
        Step.Gather order = pending.removeLast();
        int moved = chests.withdraw(self, place, order.material(), order.missing());
        kit.voice().note("Autoplay takes %d items from its chest".formatted(moved));
        if (moved == 0 && Cargo.free(self) == 0) {
            chests.shun(place);
        } else if (moved > 0 && moved < order.missing()) {
            pending.add(new Step.Gather(order.material(), order.missing() - moved));
        }
    }
}
