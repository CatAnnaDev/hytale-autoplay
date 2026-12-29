package fr.catanna.autoplay.items;

import fr.catanna.autoplay.world.Self;
import java.util.function.Predicate;

public final class Upkeep {
    private Upkeep() {}

    public static boolean urgent(Supplies bag) {
        return Menu.ready(bag) == 0 || Quiver.empty(bag);
    }

    public static Plan next(Larder larder, Planner planner, Satchel bag, Self self, Predicate<Formula> cooking) {
        Plan treat = larder.treat(planner, bag, bag.distance(Menu.KITCHEN), bag.distance(Quiver.BENCH));
        if (treat != null) {
            return treat;
        }
        Plan meal = larder.cook(planner, bag, cooking);
        if (meal != null) {
            return meal;
        }
        Plan arrows = Quiver.restock(planner, bag, bag.distance(Quiver.BENCH));
        Plan mending = arrows != null ? arrows : Mender.restock(planner, bag, self);
        return mending != null ? mending : Apothecary.restock(planner, bag);
    }
}
