package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Cargo;
import fr.catanna.autoplay.items.Garden;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.items.Sources;
import fr.catanna.autoplay.items.Tools;
import fr.catanna.autoplay.world.Self;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;

final class Gleaning implements Behavior {
    private static final long PAUSE_NANOS = 45_000_000_000L;
    private static final int VEGETABLES = 8;
    private static final int BERRIES = 5;
    private static final int ROOM = 3;

    private final Kit kit;
    private final Harvest harvest;
    private final Voyage voyage;
    private IntSet vegetables;
    private IntSet berries;
    private long triedAt = System.nanoTime() - PAUSE_NANOS;

    Gleaning(Kit kit, Harvest harvest, Voyage voyage) {
        this.kit = kit;
        this.harvest = harvest;
        this.voyage = voyage;
    }

    @Override
    public boolean act(float delta, Self self) {
        if (System.nanoTime() - triedAt < PAUSE_NANOS || !self.settled() || voyage.active()
            || !kit.shared().almanac().isDone() || !kit.threats().watch(0, self).isEmpty()) {
            return false;
        }
        IntSet wanted = wanted(self);
        if (!wanted.isEmpty() && harvest.begin(self, Prospector.breakable(self, wanted, Tools.QUICK_HITS))) {
            kit.voice().say(self, "Cueille de quoi cuisiner");
            return true;
        }
        triedAt = System.nanoTime();
        return false;
    }

    private IntSet wanted(Self self) {
        if (vegetables == null) {
            Sources sources = kit.shared().almanac().join().sources();
            vegetables = Garden.harvestable(sources.blocksFor(Garden.VEGETABLES));
            berries = Garden.harvestable(sources.blocksFor(Garden.BERRIES));
        }
        IntSet wanted = new IntOpenHashSet();
        if (Cargo.free(self) < ROOM) {
            return wanted;
        }
        Satchel bag = new Satchel(self, kit.stations());
        if (bag.count(Garden.VEGETABLES) < VEGETABLES) {
            wanted.addAll(vegetables);
        }
        if (bag.count(Garden.BERRIES) < BERRIES) {
            wanted.addAll(berries);
        }
        return wanted;
    }
}
