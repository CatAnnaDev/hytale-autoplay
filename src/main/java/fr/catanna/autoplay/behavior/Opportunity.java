package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Apothecary;
import fr.catanna.autoplay.items.Cargo;
import fr.catanna.autoplay.items.Forecast;
import fr.catanna.autoplay.items.Goals;
import fr.catanna.autoplay.items.Planner;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.items.Step;
import fr.catanna.autoplay.items.Supplies;
import fr.catanna.autoplay.items.Tools;
import fr.catanna.autoplay.world.Daylight;
import fr.catanna.autoplay.world.Self;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.List;
import java.util.stream.Collectors;
import org.joml.Vector3i;

final class Opportunity {
    private static final double RANGE = 20;
    private static final double NEARBY = 24;
    private static final double NEARBY_COST = 90;
    private static final double LINGER_RANGE = 48;
    private static final double PREPARING_RANGE = 96;
    private static final int SPARE_SLOTS = 2;
    private static final int WOOD_BATCH = 16;
    private static final int WOOD_STACK = 64;
    private static final int TRAVEL_WOOD = 30;
    private static final double LOGS_PER_ORE = 1.6;
    private static final MaterialQuantity IRON = new MaterialQuantity("Ore_Iron", null, null, 1, null);
    private static final MaterialQuantity COPPER = new MaterialQuantity("Ore_Copper", null, null, 1, null);
    private static final MaterialQuantity WOOD = new MaterialQuantity(null, Goals.WOOD, null, 1, null);

    private final Kit kit;
    private final Hunt hunt;
    private final Expedition expedition;
    private final Harvest harvest;
    private final Lantern lantern;
    private boolean stacking;

    Opportunity(Kit kit, Hunt hunt, Expedition expedition, Harvest harvest, Lantern lantern) {
        this.lantern = lantern;
        this.harvest = harvest;
        this.expedition = expedition;
        this.kit = kit;
        this.hunt = hunt;
    }

    boolean stack(Self self, Almanac almanac, Supplies bag, Step next) {
        if (next instanceof Step.Gather gather && Goals.WOOD.equals(gather.material().getResourceTypeId())) {
            stacking = true;
            return false;
        }
        int held = stacking ? bag.count(WOOD) : 0;
        int batch = Math.min(WOOD_STACK, WOOD_BATCH + (int) (LOGS_PER_ORE * (bag.count(IRON) + bag.count(COPPER))));
        stacking &= held < batch && Cargo.free(self) >= SPARE_SLOTS;
        stacking = stacking && harvest.begin(self,
            Prospector.breakable(self, almanac.sources().blocksFor(WOOD), Tools.QUICK_HITS));
        if (stacking) {
            kit.voice().say(self, "Fait des reserves de bois : " + held + " sur " + batch);
        }
        return stacking;
    }

    boolean stockWood(Self self, Almanac almanac) {
        if (new Satchel(self, kit.stations()).count(WOOD) >= TRAVEL_WOOD) {
            return false;
        }
        IntSet able = Prospector.breakable(self, almanac.sources().blocksFor(WOOD), Tools.MAX_HITS);
        boolean found = harvest.begin(self, able);
        if (found) {
            kit.voice().say(self, "Fait du bois avant le voyage");
        }
        return found;
    }

    boolean linger(Self self, Almanac almanac, Supplies supplies, Step next) {
        if (within(self, next) || Cargo.free(self) < SPARE_SLOTS || !Heal.sturdy(kit, self)
            || Daylight.outdoors(self, kit.legs().terrain())) {
            return false;
        }
        if (lantern.stock(self, almanac)) {
            return true;
        }
        if (mine(self, almanac, supplies, LINGER_RANGE, "Reste au fond pour la suite : ")) {
            return true;
        }
        kit.voice().note("Autoplay finds nothing more down here");
        return false;
    }

    boolean prepare(Self self, Almanac almanac, Supplies supplies) {
        return Cargo.free(self) >= SPARE_SLOTS && Heal.sturdy(kit, self) && !expedition.lacksTools(self)
            && (lantern.stock(self, almanac) || mine(self, almanac, supplies, PREPARING_RANGE, "Prend de l'avance : "));
    }

    private boolean mine(Self self, Almanac almanac, Supplies supplies, double range, String thought) {
        IntSet blocks = new IntOpenHashSet();
        List<MaterialQuantity> ores = new Forecast(almanac, supplies).ores(
            Apothecary.widen(new Planner(almanac, supplies).open(Goals.PROGRESSION), supplies));
        ores.forEach(ore -> blocks.addAll(almanac.sources().blocksFor(ore)));
        IntSet able = Prospector.breakable(self, blocks, Tools.MAX_HITS);
        String shopping = ores.stream().map(ore -> ore.getQuantity() + " " + Progression.name(ore))
            .collect(Collectors.joining(", "));
        if (able.isEmpty() || !expedition.closest(self, able, Math.min(range, NEARBY), NEARBY_COST)
            && !expedition.begin(self, able, range)) {
            return false;
        }
        kit.voice().say(self, thought + shopping);
        return true;
    }

    private boolean within(Self self, Step next) {
        String station = switch (next) {
            case Step.Craft craft -> craft.formula().station();
            case Step.Smelt smelt -> smelt.formula().station();
            case Step.Upgrade upgrade -> upgrade.station();
            case Step.Collect collect -> collect.station();
            case Step.Return back -> back.station();
            case Step.Place place -> place.station();
            case Step.Gather gather -> null;
            case Step.Hunt chase -> null;
            case Step.Seek seek -> null;
        };
        if (station == null) {
            return next instanceof Step.Craft;
        }
        Vector3i bench = kit.stations().locate(self, station);
        return next instanceof Step.Place
            || bench != null && self.position().distance(bench.x, bench.y, bench.z) < LINGER_RANGE / 2;
    }

    boolean seize(Self self, Almanac almanac, Supplies supplies) {
        if (Cargo.free(self) == 0 || !Heal.sturdy(kit, self)) {
            return false;
        }
        for (MaterialQuantity game : new Forecast(almanac, supplies).game(
            Apothecary.widen(new Planner(almanac, supplies).open(Goals.PROGRESSION), supplies))) {
            if (hunt.begin(self, almanac.spoils(), game, RANGE)) {
                kit.voice().say(self, "Profite du passage : " + game.getQuantity() + " " + Progression.name(game));
                return true;
            }
        }
        return false;
    }
}
