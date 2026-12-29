package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Bunk;
import fr.catanna.autoplay.items.Formula;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.items.Step;
import fr.catanna.autoplay.items.Tools;
import fr.catanna.autoplay.world.Daylight;
import fr.catanna.autoplay.world.Self;
import it.unimi.dsi.fastutil.ints.IntSet;
import org.joml.Vector3i;

final class Bedding {
    private static final double AFTERNOON_HOURS = 5;
    private static final double COMMUTE = 200;
    private static final double SEARCH_SECONDS = 150;
    private static final int MAX_SEARCHES = 10;
    private static final long PAUSE_NANOS = 30_000_000_000L;

    private final Kit kit;
    private final Bunk bunk;
    private final Harvest harvest;
    private final Hunt hunt;
    private int searches;
    private long searchAt = System.nanoTime();

    Bedding(Kit kit, Bunk bunk, Harvest harvest, Hunt hunt) {
        this.kit = kit;
        this.bunk = bunk;
        this.harvest = harvest;
        this.hunt = hunt;
    }

    void reset() {
        searches = 0;
    }

    boolean craftable(Self self) {
        if (!Satchel.lacks(self, Bunk.ITEM)) {
            return true;
        }
        Formula formula = kit.shared().almanac().join().formula(Bunk.ITEM);
        return formula != null && formula.station() == null && Handicraft.lacking(kit, self, formula).isEmpty();
    }

    boolean prepare(Self self, Pursuit pursuit) {
        long now = System.nanoTime();
        if (searches >= MAX_SEARCHES || now < searchAt || Daylight.untilDusk(self) > AFTERNOON_HOURS
            || !Satchel.lacks(self, Bunk.ITEM) || !Daylight.outdoors(self, kit.legs().terrain())) {
            return false;
        }
        searchAt = now + PAUSE_NANOS;
        Vector3i home = bunk.home(self);
        if (home != null && self.position().distance(home.x, home.y, home.z) < COMMUTE
            || pursuit.handicap(self) * self.world().getNighttimeDurationSeconds() < SEARCH_SECONDS) {
            return false;
        }
        Almanac almanac = kit.shared().almanac().join();
        Formula formula = almanac.formula(Bunk.ITEM);
        if (formula == null || formula.station() != null) {
            return false;
        }
        for (Step.Gather wanted : Handicraft.lacking(kit, self, formula)) {
            IntSet able = Prospector.breakable(
                self, almanac.sources().blocksFor(wanted.material()), Tools.QUICK_HITS);
            if (!able.isEmpty() && harvest.begin(self, able) || hunt.begin(self, almanac.spoils(), wanted.material())) {
                searches++;
                searchAt = now;
                kit.voice().say(self, "Prepare un lit pour la nuit : " + Progression.name(wanted.material()));
                return true;
            }
        }
        if (Handicraft.secure(kit, self, Bunk.ITEM)) {
            kit.voice().say(self, "Fabrique un lit pour la nuit");
        }
        return false;
    }
}
