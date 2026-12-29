package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Atlas;
import fr.catanna.autoplay.items.Endurance;
import fr.catanna.autoplay.items.Goals;
import fr.catanna.autoplay.items.Masonry;
import fr.catanna.autoplay.items.Planner;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.items.Tools;
import fr.catanna.autoplay.world.Self;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.List;

final class NightShift {
    private static final double MINE_RANGE = 32;
    private static final double MINE_COST = 90;
    private static final int LEAST_STRIKES = 200;
    private static final int MAX_DIGS = 24;
    private static final int MAX_TRIPS = 6;
    private static final List<String> GROUND = List.of("Soil_Dirt", "Rock_Stone_Cobble");

    private final Kit kit;
    private final Harvest harvest;
    private final Expedition expedition;
    private final Atlas atlas = new Atlas();
    private IntSet minerals;
    private IntSet ground;
    private int digs;
    private int trips;

    NightShift(Kit kit, Harvest harvest, Expedition expedition) {
        this.kit = kit;
        this.harvest = harvest;
        this.expedition = expedition;
    }

    void reset() {
        digs = 0;
        trips = 0;
    }

    boolean mine(Self self) {
        Almanac almanac = kit.shared().almanac().join();
        if (trips >= MAX_TRIPS || Endurance.strikes(self) < LEAST_STRIKES
            || new Planner(almanac, new Satchel(self, kit.stations())).provision(Goals.SPARE_TOOL) != null) {
            return false;
        }
        if (minerals == null) {
            minerals = almanac.sources().blocksStarting(Goals.MINED);
        }
        IntSet able = Prospector.breakable(self, minerals, Tools.MAX_HITS);
        if (able.isEmpty() || atlas.within(self, able, MINE_RANGE, 1).isEmpty() 
            || !expedition.closest(self, able, MINE_RANGE, MINE_COST) && !expedition.begin(self, able, Expedition.ANYWHERE)) {
            return false;
        }
        trips++;
        kit.voice().say(self, "Nuit : va miner sous terre");
        return true;
    }

    boolean quarry(Self self) {
        if (digs >= MAX_DIGS) {
            return false;
        }
        if (ground == null) {
            ground = new IntOpenHashSet();
            for (String item : GROUND) {
                ground.addAll(kit.shared().almanac().join().sources().blocksStarting(item));
            }
        }
        IntSet able = Prospector.breakable(self, ground, Tools.MAX_HITS);
        if (able.isEmpty() || !harvest.begin(self, able)) {
            return false;
        }
        digs++;
        kit.voice().say(self, "Prend des blocs pour un abri, " + Masonry.bricks(self) + " en poche");
        return true;
    }
}
