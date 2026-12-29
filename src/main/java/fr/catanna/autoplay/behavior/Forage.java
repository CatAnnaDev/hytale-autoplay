package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Apothecary;
import fr.catanna.autoplay.items.Cargo;
import fr.catanna.autoplay.items.Forecast;
import fr.catanna.autoplay.items.Goals;
import fr.catanna.autoplay.items.Planner;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.world.Self;

final class Forage {
    private static final long GLANCE_NANOS = 1_500_000_000L;

    private final Kit kit;
    private final Hunt hunt;
    private final Patrol patrol = new Patrol();
    private long glancedAt = System.nanoTime() - GLANCE_NANOS;

    Forage(Kit kit, Hunt hunt) {
        this.kit = kit;
        this.hunt = hunt;
    }

    boolean spot(Self self, double range) {
        long now = System.nanoTime();
        if (now - glancedAt < GLANCE_NANOS || kit.shared().behest().pending() || !kit.shared().almanac().isDone() || !able(self)) {
            return false;
        }
        glancedAt = now;
        Almanac almanac = kit.shared().almanac().join();
        Satchel bag = new Satchel(self, kit.stations());
        for (MaterialQuantity game : new Forecast(almanac, bag).game(
            Apothecary.widen(new Planner(almanac, bag).open(Goals.PROGRESSION), bag))) {
            if (hunt.begin(self, almanac.spoils(), game, range)) {
                kit.voice().say(self, "Gibier en vue : " + game.getQuantity() + " " + Progression.name(game));
                return true;
            }
        }
        return false;
    }

    boolean patrols(Self self, boolean gameSought) {
        return gameSought && able(self) && patrol.due(System.nanoTime());
    }

    private boolean able(Self self) {
        return Cargo.free(self) > 0 && Heal.sturdy(kit, self);
    }
}
