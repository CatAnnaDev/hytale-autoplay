package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.items.Formula;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.items.Step;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.motion.PathFinder;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import org.joml.Vector3dc;
import org.joml.Vector3i;

final class Workshop implements Behavior {
    private static final double REACH = 3.2;
    private static final double WORKING_REACH = 4.6;
    private static final double BULK = 1.5;
    private static final double TRAVEL_RANGE = 16;
    private static final int MAX_LEGS = 8;
    private static final float PLACE_SECONDS = 0.3f;
    private static final float PATIENCE_SECONDS = 60;
    private static final float SECONDS_PER_BLOCK = 0.4f;
    private static final float BATCH_SECONDS = 480;
    private static final float ATTENDED_SECONDS = 10;
    private static final String TANNERY = "Tannery";
    private static final float UPGRADE_SECONDS = 20;

    private final Kit kit;
    private Step job;
    private Vector3i site;
    private float worked;
    private float walked;
    private float patience;
    private int legs;
    private boolean loaded;
    private final Kiln kiln;
    private final Plot plot;
    private final Rounds rounds;
    private Rounds.Visit visit;
    private int level;

    Workshop(Kit kit) {
        this.kit = kit;
        plot = new Plot(kit);
        kiln = Embers.kindle(kit);
        rounds = new Rounds(kit, kiln);
    }

    boolean begin(Self self, Step step) {
        legs = 0;
        Vector3i found = step instanceof Step.Place place ? plot.find(self, place.rooted()) : bench(self, step);
        if (found == null || !(step instanceof Step.Place) && !approach(self, found)) {
            return false;
        }
        job = step;
        site = found;
        worked = 0;
        walked = 0;
        patience = PATIENCE_SECONDS + SECONDS_PER_BLOCK * (float) distance(self.position(), found);
        loaded = step instanceof Step.Collect;
        return true;
    }

    Vector3i bench(Self self, Step step) {
        return switch (step) {
            case Step.Craft craft ->
                kit.stations().locate(self, craft.formula().station(), Math.max(1, craft.formula().tier()));
            case Step.Smelt smelt -> kit.stations().locate(self, smelt.formula().station());
            case Step.Collect collect -> visit != null ? visit.site() : kit.stations().locate(self, collect.station());
            case Step.Upgrade upgrade -> plot.upgraded(self, upgrade.station());
            case Step.Return back -> kit.stations().locate(self, back.station(), back.tier());
            case Step.Place place -> null;
            case Step.Gather _, Step.Hunt _, Step.Seek _ -> null;
        };
    }

    int pending(MaterialQuantity material, Vector3dc from) {
        return kiln.pending(material, from, kit.records().hoard()::ready);
    }

    boolean fires(Vector3i place) {
        return kiln.holds(place);
    }

    boolean cooks(Formula formula, Vector3dc from) {
        return kiln.cooks(formula, from);
    }

    void slept(double seconds) {
        kiln.hasten(seconds, System.nanoTime());
    }

    boolean resume(Self self) {
        visit = rounds.next(self);
        return visit != null && begin(self, new Step.Collect(visit.station()));
    }

    @Override
    public boolean act(float delta, Self self) {
        if (job == null) {
            return false;
        }
        kit.marker().block(self, site);
        if (distance(self.position(), site) > WORKING_REACH
            || !sees(self.position().x(), self.position().y(), self.position().z(), site)) {
            approach(delta, self);
            return true;
        }
        kit.legs().stop();
        kit.legs().rest(self);
        kit.legs().face(self, site.x + 0.5, site.y + 0.5, site.z + 0.5);
        worked += delta;
        switch (job) {
            case Step.Place place -> {
                if (worked >= PLACE_SECONDS) {
                    finish(plot.lay(self, place.item(), site), place.item());
                }
            }
            case Step.Craft craft -> {
                if (worked >= Math.max(PLACE_SECONDS, craft.formula().recipe().getTimeSeconds())) {
                    finish(kit.stations().craft(self, site, craft.formula()), craft.formula().output());
                }
            }
            case Step.Smelt smelt -> smelt(self, smelt.formula(), batch(self, smelt));
            case Step.Collect collect -> empty(self, collect.station());
            case Step.Upgrade upgrade -> improve(self, upgrade.station());
            case Step.Gather _, Step.Hunt _, Step.Seek _, Step.Return _ -> job = null;
        }
        return true;
    }

    @Override
    public boolean patient() {
        return job != null && loaded;
    }

    @Override
    public void interrupt() {
        job = null;
    }

    private boolean approach(Self self, Vector3i place) {
        return distance(self.position(), place) > TRAVEL_RANGE || legs % 2 == 1
            ? kit.legs().head(self.position(), place.x, place.y, place.z)
            : kit.legs().stand(self.position(), cell -> near(cell, place)
                && sees(cell.x() + 0.5, cell.y(), cell.z() + 0.5, place));
    }

    private void approach(float delta, Self self) {
        walked += delta;
        Navigation.Progress progress = kit.legs().go(delta, self);
        if (progress != Navigation.Progress.MOVING && self.settled() && ++legs <= MAX_LEGS && approach(self, site)) {
            return;
        }
        if (progress != Navigation.Progress.MOVING && self.settled() || walked > patience) {
            kit.voice().note("Autoplay cannot reach its workstation, " + progress);
            job = null;
        }
    }

    private void smelt(Self self, Formula formula, int times) {
        if (!loaded) {
            kit.stations().collect(self, site);
            loaded = kit.stations().load(self, site, formula, times);
            float seconds = times * formula.recipe().getTimeSeconds();
            if (!loaded) {
                finish(false, formula.output());
            } else if (seconds > ATTENDED_SECONDS) {
                kiln.fire(site, formula, times, seconds, System.nanoTime());
                kit.voice().say(self, "Laisse cuire %d %s, revient dans %.0f s".formatted(
                    times, Names.pretty(formula.output()), seconds));
                job = null;
            }
            return;
        }
        empty(self, formula.output());
    }

    private void empty(Self self, String item) {
        Kiln.Firing firing = visit == null ? null : visit.firing();
        if (firing != null && kit.stations().busy(self, site)) {
            int left = firing.times() - kit.stations().skim(self, site) / firing.formula().quantity();
            if (left > 0) {
                kiln.fire(site, firing.formula(), left, left * firing.formula().recipe().getTimeSeconds(),
                    System.nanoTime());
                kit.voice().say(self, "Prend ce qui est cuit, il en reste " + left);
            }
            finish(true, firing.formula().output());
            return;
        }
        if (job instanceof Step.Collect && kit.stations().busy(self, site)) {
            rounds.postpone();
            finish(kit.stations().skim(self, site) > 0, item);
            return;
        }
        if (!kit.stations().busy(self, site)) {
            finish(kit.stations().collect(self, site) > 0, item);
        }
    }

    private void improve(Self self, String station) {
        if (!loaded) {
            level = kit.stations().level(self, station);
            loaded = kit.stations().upgrade(self, site);
            worked = 0;
        }
        boolean done = kit.stations().level(self, station) > level;
        if (!loaded || done || worked > UPGRADE_SECONDS) {
            kit.stations().release(self);
            finish(done, station + " " + (level + 1));
        }
    }

    private int batch(Self self, Step.Smelt smelt) {
        float seconds = smelt.formula().recipe().getTimeSeconds();
        Satchel bag = new Satchel(self, kit.stations());
        int held = smelt.formula().inputs().stream().mapToInt(input -> bag.count(input) / input.getQuantity())
            .min().orElse(smelt.times());
        return seconds <= 0 ? smelt.times() : Math.clamp(
            (int) (Math.min(BATCH_SECONDS, fueled(self, smelt)) / seconds), 1, Math.max(1, held));
    }

    private static double fueled(Self self, Step.Smelt smelt) {
        return smelt.formula().station().equals(TANNERY) ? BATCH_SECONDS : Satchel.burnSeconds(self);
    }

    private void finish(boolean done, String item) {
        kit.voice().note("Autoplay workshop " + (done ? "made " : "failed on ") + item);
        job = null;
    }

    private boolean sees(double x, double y, double z, Vector3i place) {
        double eye = y + Self.EYE_HEIGHT;
        double dx = place.x + 0.5 - x;
        double dy = place.y + 0.5 - eye;
        double dz = place.z + 0.5 - z;
        double share = 1 - BULK / Math.max(BULK, Math.sqrt(dx * dx + dy * dy + dz * dz));
        return kit.legs().terrain().visible(x, eye, z, (int) Math.floor(x + dx * share),
            (int) Math.floor(eye + dy * share), (int) Math.floor(z + dz * share));
    }

    private static boolean near(PathFinder.Step step, Vector3i site) {
        return Math.hypot(step.x() - site.x, step.z() - site.z) <= REACH && Math.abs(step.y() - site.y) <= 1
            && Math.max(Math.abs(step.x() - site.x), Math.abs(step.z() - site.z)) > 1;
    }

    private static double distance(Vector3dc position, Vector3i site) {
        return position.distance(site.x + 0.5, site.y, site.z + 0.5);
    }
}
