package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Contraptions;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.items.Step;
import fr.catanna.autoplay.items.Tinkering;
import fr.catanna.autoplay.world.Self;
import java.util.List;

final class Commission {
    enum State { NONE, FETCHING, READY }

    private final Kit kit;
    private final Stowage stowage;
    private List<Tinkering.Task> planned = List.of();
    private List<Tinkering.Task> attempted = List.of();

    Commission(Kit kit, Stowage stowage) {
        this.kit = kit;
        this.stowage = stowage;
    }

    State check(Self self, double distance) {
        planned = List.of();
        if (!kit.shared().almanac().isDone()) {
            return State.NONE;
        }
        Satchel bag = new Satchel(self, kit.stations());
        Tinkering.Order order =
            Contraptions.due(self, kit.shared().almanac().join(), stowage.reserves(self, bag), distance);
        if (order == null || order.tasks().equals(attempted)) {
            attempted = order == null ? List.of() : attempted;
            return State.NONE;
        }
        List<Step.Gather> lacking = Contraptions.lacking(order, bag);
        if (!lacking.isEmpty()) {
            return stowage.fetch(self, lacking) ? State.FETCHING : State.NONE;
        }
        planned = order.tasks();
        return State.READY;
    }

    void depart() {
        attempted = planned;
    }
}
