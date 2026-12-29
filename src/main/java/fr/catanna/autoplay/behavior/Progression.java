package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Goals;
import fr.catanna.autoplay.items.Plan;
import fr.catanna.autoplay.items.Ledger;
import fr.catanna.autoplay.items.Planner;
import fr.catanna.autoplay.items.Reserves;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.items.Scarcity;
import fr.catanna.autoplay.items.Step;
import fr.catanna.autoplay.items.Supplies;
import fr.catanna.autoplay.items.Upkeep;
import fr.catanna.autoplay.motion.Itinerary;
import fr.catanna.autoplay.world.Daylight;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Stopwatch;
import java.util.List;
import org.joml.Vector3i;

final class Progression implements Behavior {
    private static final float THINK_SECONDS = 0.5f;
    private static final float SETTLING_SECONDS = 1;
    private static final int ADVENTURE_TIER = 1;
    private static final double TREK = 300;
    private static final double YARD = 56;

    private final Kit kit;
    private final Seeker seeker;
    private final Expedition expedition;
    private final Workshop workshop;
    private final Homecoming homecoming;
    private final Stowage stowage;
    private final Haul haul;
    private final Kitchen kitchen;
    private final Lantern lantern;
    private final Quarry quarry;
    private final Opportunity opportunity;
    private final Voyage voyage;
    private final Pilgrimage pilgrimage;
    private final Adventures adventures;
    private final Interlude interlude;
    private final Scarcity scarcity = new Scarcity();
    private final Heading heading;
    private final Strays strays;
    private float untilThought;
    private boolean busy;

    Progression(Kit kit, Harvest harvest, Expedition expedition, Workshop workshop,
                Homecoming homecoming, Stowage stowage, Lantern lantern, Hunt hunt, Stalk stalk, Voyage voyage,
                Pilgrimage pilgrimage, Adventures adventures, Forage forage, Heading heading, Bargain bargain, Strays strays) {
        this.kit = kit;
        this.heading = heading;
        this.strays = strays;
        this.expedition = expedition;
        this.workshop = workshop;
        this.homecoming = homecoming;
        this.stowage = stowage;
        this.lantern = lantern;
        quarry = new Quarry(kit, hunt, stalk, voyage, scarcity);
        opportunity = new Opportunity(kit, hunt, expedition, harvest, lantern);
        seeker = new Seeker(kit, harvest, expedition, voyage, opportunity, bargain, adventures, homecoming,
            scarcity);
        this.voyage = voyage;
        haul = new Haul(kit, stowage, voyage);
        kitchen = new Kitchen(workshop);
        this.pilgrimage = pilgrimage;
        this.adventures = adventures;
        interlude = new Interlude(kit, forage, homecoming, opportunity, scarcity);
    }

    @Override
    public boolean relays() {
        return true;
    }

    @Override
    public boolean act(float delta, Self self) {
        untilThought -= delta;
        if (busy && !self.settled() && untilThought > -SETTLING_SECONDS) {
            kit.legs().rest(self);
            return true;
        }
        if (untilThought > 0 && !busy || !self.settled() || !kit.shared().almanac().isDone()) {
            return false;
        }
        untilThought = THINK_SECONDS;
        busy = decide(self);
        return busy;
    }

    private boolean decide(Self self) {
        String tidied = kit.hands().dress(self);
        if (tidied != null) {
            kit.voice().say(self, tidied);
        }
        if (voyage.resume(self) || haul.unload(self)) {
            return true;
        }
        Almanac almanac = kit.shared().almanac().join();
        almanac.study(self, kit.shared().memory());
        Satchel bag = new Satchel(self, kit.stations());
        boolean hunting = !expedition.lacksTools(self) && quarry.holds(self, almanac, bag);
        if (workshop.resume(self)) {
            kit.voice().say(self, "Recupere le contenu du four");
            return true;
        }
        Planner carried = new Planner(almanac, new Ledger(bag));
        if ((!hunting && !kit.shared().behest().pending() || Upkeep.urgent(bag)) && kitchen.feed(self, almanac, carried, bag, plan -> perform(self, almanac, plan))) {
            return true;
        }
        Reserves reserves = stowage.reserves(self, bag);
        Supplies ledger = new Ledger(reserves);
        if (hunting) {
            Plan ready = quarry.ready(almanac, ledger, Outlook.of(kit, self, scarcity, workshop));
            return ready != null && execute(self, almanac, reserves, ready) || quarry.search(self, almanac);
        }
        long start = System.nanoTime();
        Plan plan = adventures.consider(self, almanac, ledger, expedition.lacksTools(self) ? carried.spare(Goals.SPARE_TOOL)
            : plan(self, new Planner(almanac, ledger, Outlook.of(kit, self, scarcity, workshop)), carried, ledger));
        Stopwatch.lap("plan", start);
        Supplies outlook = new Ledger(new Reserves(ledger, material -> workshop.pending(material, self.position())));
        if (plan == null) {
            return adventures.depart(self, bag) || interlude.fill(self, almanac, outlook);
        }
        commit(plan, new Planner(almanac, ledger), bag);
        boolean asked = kit.shared().behest().pending();
        if (!asked && (adventures.depart(self, bag) || !heading.midway(bag::count, System.nanoTime()) && Goals.tier(plan.reasons().getFirst()) > ADVENTURE_TIER
            && !Daylight.night(self) && Daylight.outdoors(self, kit.legs().terrain()) && (adventures.raid(self) || pilgrimage.begin(self)))) {
            return true;
        }
        if (!asked && (opportunity.seize(self, almanac, outlook)
            || opportunity.stack(self, almanac, bag, plan.step())
            || !mined(plan) && opportunity.linger(self, almanac, outlook, plan.step()))) {
            kit.voice().plan(self, plan);
            return true;
        }
        if (mined(plan) && lantern.stock(self, almanac)) {
            return true;
        }
        return execute(self, almanac, reserves, plan);
    }

    private boolean execute(Self self, Almanac almanac, Reserves reserves, Plan plan) {
        List<Step.Gather> lacking = reserves.lacking(plan.step());
        if (!lacking.isEmpty()) {
            kit.voice().plan(self, plan);
            return strays.tidy(self) || haul.fetch(self, lacking);
        }
        return perform(self, almanac, plan);
    }

    private void commit(Plan plan, Planner planner, Satchel bag) {
        String goal = plan.reasons().getFirst();
        long now = System.nanoTime();
        if (Goals.PROGRESSION.stream().noneMatch(choices -> choices.getFirst().equals(goal))) {
            return;
        }
        if (heading.follow(goal, () -> planner.pending(Goals.PROGRESSION), now)) {
            kit.voice().note("Autoplay sets course for %s, aside %s, done %s".formatted(
                goal, heading.asides(), heading.done()));
        }
        heading.take(plan.step(), bag::count, now);
    }

    boolean perform(Self self, Almanac almanac, Plan plan) {
        kit.voice().plan(self, plan);
        long start = System.nanoTime();
        boolean begun = carry(self, almanac, plan);
        Stopwatch.lap(plan.step().getClass().getSimpleName(), start);
        return begun;
    }

    private boolean carry(Self self, Almanac almanac, Plan plan) {
        return switch (plan.step()) {
            case Step.Gather _, Step.Seek _, Step.Hunt _ when strays.tidy(self) -> true;
            case Step.Gather gather -> seeker.gather(self, almanac, gather);
            case Step.Seek seek -> seeker.seek(self, almanac, seek);
            case Step.Hunt chase -> quarry.chase(self, almanac, chase);
            case Step.Craft craft when craft.formula().station() == null -> {
                boolean made = kit.hands().craft(self, craft.formula().recipe());
                kit.voice().say(self, (made ? "Fabrique " : "Rate la fabrication de ")
                    + Names.pretty(craft.formula().output()));
                yield made;
            }
            case Step.Craft craft -> work(self, craft, "Fabrique " + Names.pretty(craft.formula().output()));
            case Step.Smelt smelt ->
                work(self, smelt, "Fond " + smelt.times() + " " + Names.pretty(smelt.formula().output()));
            case Step.Upgrade upgrade -> work(self, upgrade, "Ameliore " + upgrade.station());
            case Step.Collect collect -> work(self, collect, "Vide " + collect.station());
            case Step.Return back -> work(self, back, "Reprend le travail a l'etabli");
            case Step.Place place -> work(self, place, "Pose " + Names.pretty(place.item()));
        };
    }

    private Plan plan(Self self, Planner planner, Planner carried, Supplies reserves) {
        Plan asked = kit.shared().behest().plan(self, kit.voice(), planner, reserves,
            kit.shared().almanac().join().codex());
        Plan fare = asked != null ? asked : voyage.ferry().fare(self, planner);
        Plan plan = fare == null ? planner.next(Goals.PROGRESSION, heading.favoured(System.nanoTime())) : fare;
        Plan provision = mined(plan) ? carried.provision(Goals.SPARE_TOOL) : null;
        return provision == null ? plan : provision;
    }

    private static boolean mined(Plan plan) {
        return plan != null && plan.step() instanceof Step.Gather gather && gather.material().getItemId() != null
            && gather.material().getItemId().startsWith(Goals.MINED);
    }

    private boolean work(Self self, Step step, String thought) {
        Vector3i bench = workshop.bench(self, step);
        boolean homeward = step instanceof Step.Place place && place.rooted()
            || step instanceof Step.Upgrade && bench == null;
        bench = homeward ? kit.records().hearth() : bench;
        double limit = homeward ? YARD : TREK;
        if (bench != null && away(self, bench) > YARD && strays.tidy(self)) {
            return true;
        }
        if (bench != null && away(self, bench) > limit) {
            voyage.travel(self, new Itinerary.Waypoint(bench.x, bench.z), "la base");
            kit.voice().say(self, "Rentre a la base, puis : " + thought);
            return true;
        }
        if (workshop.begin(self, step)) {
            kit.voice().say(self, thought);
            return true;
        }
        if (homeward && workshop.begin(self, new Step.Return(Annex.WORKBENCH, 1))) {
            kit.voice().say(self, "Rentre dans sa base, puis : " + thought);
            return true;
        }
        boolean climbing = homecoming.begin(self);
        kit.voice().say(self, (climbing ? "Remonte, puis : " : "Cherche une place, puis : ") + thought);
        return climbing;
    }

    private static double away(Self self, Vector3i place) {
        return self.position().distance(place.x, place.y, place.z);
    }

    static String name(MaterialQuantity material) {
        return Names.pretty(material.getItemId() == null ? material.getResourceTypeId() : material.getItemId());
    }
}
