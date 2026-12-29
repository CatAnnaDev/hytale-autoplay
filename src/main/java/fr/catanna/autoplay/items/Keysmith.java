package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.List;
import java.util.function.Predicate;

public final class Keysmith {
    private final Lore lore;
    private final Supplies supplies;

    public Keysmith(Lore lore, Supplies supplies) {
        this.lore = lore;
        this.supplies = supplies;
    }

    public static Lore lore(Lore common, int memories) {
        return Arcana.compile(common, memories);
    }

    public Plan next(Plan routine, Muster muster, boolean padded, Predicate<Venture> open) {
        Venture venture = Venture.choose(muster.tier(), choice -> open.test(choice) && reachable(choice));
        if (venture == null || routine != null && Goals.tier(routine.reasons().getFirst()) <= venture.tier()) {
            return routine;
        }
        Plan errand = padded && owned(venture.key()) ? provision(venture, muster) : forge(venture, padded);
        return errand == null ? routine : errand;
    }

    private boolean reachable(Venture venture) {
        if (owned(venture.key())) {
            return true;
        }
        Formula formula = lore.formula(venture.key());
        return formula != null && formula.station() != null
            && (lore.stationItem(formula.station()) != null && lore.formula(lore.stationItem(formula.station())) != null
                || supplies.placed(formula.station()));
    }

    private Plan forge(Venture venture, boolean padded) {
        Planner planner = new Planner(lore, supplies);
        if (padded) {
            return planner.make(venture.key(), 1);
        }
        return owned(Arcana.PAD)
            ? new Plan(new Step.Place(Arcana.PAD, Arcana.PAD), List.of(venture.key(), Arcana.PAD), List.of(), List.of())
            : planner.make(Arcana.PAD, 1);
    }

    private Plan provision(Venture venture, Muster muster) {
        Planner planner = new Planner(lore, supplies);
        if (muster.arrows() < venture.arrows()) {
            Plan arrows = planner.make(Quiver.ARROW, venture.arrows() - muster.arrows());
            if (arrows != null) {
                return arrows;
            }
        }
        if (muster.meals() < venture.meals()) {
            for (String meal : Goals.MEALS) {
                Plan cooking = planner.make(meal, venture.meals() - muster.meals());
                if (cooking != null) {
                    return cooking;
                }
            }
        }
        return null;
    }

    private boolean owned(String item) {
        return supplies.count(new MaterialQuantity(item, null, null, 1, null)) > 0;
    }
}
