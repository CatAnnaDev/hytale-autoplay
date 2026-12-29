package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Cargo;
import fr.catanna.autoplay.items.Formula;
import fr.catanna.autoplay.items.Reserves;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.items.Step;
import fr.catanna.autoplay.world.Self;
import java.util.List;

final class Handicraft {
    private Handicraft() {}

    static boolean secure(Kit kit, Self self, String item) {
        return !Satchel.lacks(self, item) || make(kit, self, item);
    }

    static boolean make(Kit kit, Self self, String item) {
        if (!kit.shared().almanac().isDone()) {
            return false;
        }
        Formula formula = kit.shared().almanac().join().formula(item);
        return formula != null && formula.station() == null && Cargo.free(self) > 0 && lacking(kit, self, formula).isEmpty()
            && kit.hands().craft(self, formula.recipe());
    }

    static List<Step.Gather> lacking(Kit kit, Self self, Formula formula) {
        return new Reserves(new Satchel(self, kit.stations()), material -> 0).lacking(new Step.Craft(formula));
    }
}
