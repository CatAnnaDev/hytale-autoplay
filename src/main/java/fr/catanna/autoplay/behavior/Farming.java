package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Cargo;
import fr.catanna.autoplay.items.Garden;
import fr.catanna.autoplay.items.Plan;
import fr.catanna.autoplay.items.Planner;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.items.Step;
import fr.catanna.autoplay.items.Tools;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Daylight;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.joml.Vector3i;

final class Farming implements Behavior {
    static final String FIELD = "Champ";

    private static final String BASE = "Workbench";
    private static final double AROUND = 48;
    private static final int STAKE = 4;
    private static final int SEED_PRICE = 2;
    private static final int MAX_CHORES = 80;
    private static final float HANDLE_SECONDS = 0.35f;
    private static final float LIMIT_SECONDS = 25;
    private static final long GLANCE_NANOS = 5_000_000_000L;
    private static final long PAUSE_NANOS = 300_000_000_000L;

    private final Kit kit;
    private final Harvest harvest;
    private final Workshop workshop;
    private final Voyage voyage;
    private final Errand errand;
    private final Poise poise;
    private final Set<Vector3i> shunned = new HashSet<>();
    private Vector3i plot;
    private Vector3i ground;
    private Acreage.Chore chore = Acreage.Chore.NONE;
    private float spent;
    private int chores;
    private long restUntil = System.nanoTime();

    Farming(Kit kit, Harvest harvest, Workshop workshop, Voyage voyage) {
        this.kit = kit;
        this.harvest = harvest;
        this.workshop = workshop;
        this.voyage = voyage;
        errand = new Errand(kit);
        poise = new Poise(kit, HANDLE_SECONDS);
    }

    @Override
    public boolean act(float delta, Self self) {
        if (plot != null) {
            return work(delta, self);
        }
        if (System.nanoTime() < restUntil || !self.settled()) {
            return false;
        }
        boolean busy = kit.shared().almanac().isDone() && !voyage.active() && Cargo.free(self) > 0
            && kit.threats().watch(0, self).isEmpty() && choose(self);
        if (!busy) {
            chores = 0;
            rest(shunned.isEmpty() ? GLANCE_NANOS : PAUSE_NANOS);
            shunned.clear();
        } else if (++chores > MAX_CHORES) {
            chores = 0;
            interrupt();
            rest(PAUSE_NANOS);
            return false;
        }
        return busy;
    }

    @Override
    public void interrupt() {
        plot = null;
        chore = Acreage.Chore.NONE;
    }

    private void rest(long nanos) {
        restUntil = Math.max(restUntil, System.nanoTime() + nanos);
    }

    private boolean choose(Self self) {
        Satchel bag = new Satchel(self, kit.stations());
        int carried = bag.count(Garden.SEEDS);
        int seeds = Acreage.seeds(carried, bag.count(Garden.ESSENCE), SEED_PRICE);
        List<Vector3i> plots = Acreage.plots(kit.records().places(FIELD), self.position(), AROUND);
        if (plots.isEmpty()) {
            return seeds >= STAKE && settle(self, bag);
        }
        int beds = 0;
        for (Vector3i soil : plots) {
            beds += Garden.tilled(block(soil, 0)) && growth(soil) == Acreage.Growth.EMPTY ? 1 : 0;
        }
        Vector3i bed = null;
        for (Vector3i soil : plots) {
            Acreage.Chore found = Acreage.judge(
                Garden.tilled(block(soil, 0)), Garden.arable(block(soil, 0)), growth(soil), seeds, beds);
            if (found == Acreage.Chore.NONE || shunned.contains(soil)) {
                continue;
            }
            if (found == Acreage.Chore.SOW) {
                bed = bed == null ? soil : bed;
            } else if (found == Acreage.Chore.TILL && !Garden.equipped(self)) {
                return procure(self, bag, Garden.HOE);
            } else {
                return head(self, soil, found);
            }
        }
        if (bed == null) {
            return false;
        }
        return carried < Math.min(beds, seeds) ? procure(self, bag, Garden.SEED) : head(self, bed, Acreage.Chore.SOW);
    }

    private void abandon() {
        kit.voice().note("Autoplay leaves plot %d %d %d".formatted(plot.x, plot.y, plot.z));
        shunned.add(ground);
        kit.legs().stop();
        interrupt();
    }

    private boolean settle(Self self, Satchel bag) {
        Vector3i base = kit.stations().locate(self, BASE);
        if (base == null || self.position().distance(base.x, base.y, base.z) > AROUND) {
            return false;
        }
        Vector3i center = Acreage.site(base, this::fertile);
        if (center == null) {
            rest(PAUSE_NANOS);
            return false;
        }
        if (!Garden.equipped(self)) {
            return procure(self, bag, Garden.HOE);
        }
        kit.records().remember(FIELD, center);
        kit.voice().say(self, "Ouvre un petit champ pres de la base");
        return true;
    }

    private boolean procure(Self self, Satchel bag, String item) {
        Almanac almanac = kit.shared().almanac().join();
        Plan plan = new Planner(almanac, bag).make(item, 1);
        boolean started = plan != null && switch (plan.step()) {
            case Step.Craft craft when craft.formula().station() == null ->
                kit.hands().craft(self, craft.formula().recipe());
            case Step.Craft craft -> workshop.begin(self, craft);
            case Step.Place place -> workshop.begin(self, place);
            case Step.Gather gather -> harvest.begin(self, Prospector.breakable(
                self, almanac.sources().blocksFor(gather.material()), Tools.QUICK_HITS));
            default -> false;
        };
        if (started) {
            kit.voice().say(self, "Prepare le champ");
        } else {
            rest(PAUSE_NANOS);
        }
        return started;
    }

    private boolean head(Self self, Vector3i soil, Acreage.Chore found) {
        Vector3i target = found == Acreage.Chore.TILL ? soil : new Vector3i(soil.x, soil.y + 1, soil.z);
        plot = target;
        ground = soil;
        if (!errand.begin(self, target)) {
            abandon();
            return true;
        }
        chore = found;
        spent = 0;
        poise.reset();
        return true;
    }

    private boolean work(float delta, Self self) {
        spent += delta;
        if (spent > LIMIT_SECONDS) {
            abandon();
            return false;
        }
        if (!Poise.reaches(kit, self, plot) || !self.settled()) {
            if (errand.advance(delta, self) == Navigation.Progress.STUCK) {
                abandon();
                return false;
            }
            return true;
        }
        kit.legs().stop();
        kit.marker().block(self, plot);
        if (chore == Acreage.Chore.CLEAR || chore == Acreage.Chore.REAP) {
            pick(delta, self);
            return true;
        }
        if (poise.ready(delta, self, plot)) {
            boolean done = chore == Acreage.Chore.TILL ? kit.hands().till(self, kit.blocks(), plot)
                : kit.hands().sow(self, kit.blocks(), plot);
            kit.voice().note("Autoplay farm %s at %d %d %d: %s".formatted(chore, plot.x, plot.y, plot.z, done));
            if (done) {
                interrupt();
            } else {
                abandon();
            }
        }
        return true;
    }

    private void pick(float delta, Self self) {
        int before = kit.blocks().getBlock(plot.x, plot.y, plot.z);
        boolean due = chore == Acreage.Chore.REAP ? Garden.ripe(before) : Garden.weed(before);
        if (!due) {
            kit.voice().note("Autoplay farm %s at %d %d %d".formatted(chore, plot.x, plot.y, plot.z));
            interrupt();
            return;
        }
        kit.legs().rest(self);
        kit.hands().gather(delta, self, plot);
    }

    private boolean fertile(Vector3i soil) {
        Acreage.Growth above = growth(soil);
        Terrain terrain = kit.legs().terrain();
        return Garden.arable(block(soil, 0)) && (above == Acreage.Growth.EMPTY || above == Acreage.Growth.WEED)
            && terrain.at(soil.x, soil.y + 1, soil.z) == Terrain.Cell.OPEN
            && terrain.at(soil.x, soil.y + 2, soil.z) == Terrain.Cell.OPEN
            && Daylight.underSky(terrain, soil.x, soil.y + 1, soil.z);
    }

    private Acreage.Growth growth(Vector3i soil) {
        int above = block(soil, 1);
        return above == 0 ? Acreage.Growth.EMPTY : Garden.ripe(above) ? Acreage.Growth.RIPE
            : Garden.growing(above) ? Acreage.Growth.GROWING
            : Garden.weed(above) ? Acreage.Growth.WEED : Acreage.Growth.BLOCKED;
    }

    private int block(Vector3i soil, int height) {
        return kit.blocks().getBlock(soil.x, soil.y + height, soil.z);
    }
}
