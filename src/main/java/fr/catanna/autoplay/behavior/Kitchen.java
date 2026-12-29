package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Larder;
import fr.catanna.autoplay.items.Plan;
import fr.catanna.autoplay.items.Planner;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.items.Upkeep;
import fr.catanna.autoplay.world.Self;
import java.util.function.Predicate;

final class Kitchen {
    private static final long MEAL_RETRY_NANOS = 20_000_000_000L;
    private static final long GAME_RETRY_NANOS = 90_000_000_000L;

    private final Workshop workshop;
    private Larder larder;
    private long huntedAt = System.nanoTime() - GAME_RETRY_NANOS;
    private long cookedAt = huntedAt;

    Kitchen(Workshop workshop) {
        this.workshop = workshop;
    }

    boolean feed(Self self, Almanac almanac, Planner planner, Satchel satchel, Predicate<Plan> perform) {
        if (larder == null) {
            larder = new Larder(almanac);
        }
        long now = System.nanoTime();
        if (now - huntedAt >= GAME_RETRY_NANOS) {
            Plan chase = larder.hunt(satchel);
            if (chase != null && perform.test(chase)) {
                return true;
            }
            huntedAt = chase == null ? huntedAt : now;
        }
        if (now - cookedAt >= MEAL_RETRY_NANOS) {
            Plan cooking = Upkeep.next(larder, planner, satchel, self,
                formula -> workshop.cooks(formula, self.position()));
            if (cooking != null && perform.test(cooking)) {
                return true;
            }
            cookedAt = cooking == null ? cookedAt : now;
        }
        return false;
    }
}
