package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Cargo;
import fr.catanna.autoplay.items.Goals;
import fr.catanna.autoplay.items.Tools;
import fr.catanna.autoplay.world.Daylight;
import fr.catanna.autoplay.world.Self;
import it.unimi.dsi.fastutil.ints.IntSet;

final class Windfall implements Behavior {
    private static final float GLANCE_SECONDS = 1.5f;
    private static final double RANGE = 12;
    private static final double DEEP_COST = 28;
    private static final double SURFACE_COST = 12;
    private static final int SPARE_SLOTS = 2;

    private final Kit kit;
    private final Expedition expedition;
    private IntSet ores;
    private float untilGlance;

    Windfall(Kit kit, Expedition expedition) {
        this.kit = kit;
        this.expedition = expedition;
    }

    @Override
    public boolean relays() {
        return true;
    }

    @Override
    public boolean act(float delta, Self self) {
        untilGlance -= delta;
        if (untilGlance > 0 || !self.settled() || !kit.shared().almanac().isDone()) {
            return false;
        }
        untilGlance = GLANCE_SECONDS;
        if (kit.shared().behest().pending() || Cargo.free(self) < SPARE_SLOTS || expedition.lacksTools(self)
            || kit.records().deed().grounds(Prospector.cell(self)) || !Heal.sturdy(kit, self)) {
            return false;
        }
        if (ores == null) {
            ores = kit.shared().almanac().join().sources().blocksStarting(Goals.MINED);
        }
        IntSet able = Prospector.breakable(self, ores, Tools.MAX_HITS);
        boolean surface = Daylight.outdoors(self, kit.legs().terrain());
        if (able.isEmpty() || !expedition.closest(self, able, RANGE, surface ? SURFACE_COST : DEEP_COST)) {
            return false;
        }
        kit.voice().say(self, "Prend tout le minerai a portee");
        return true;
    }
}
