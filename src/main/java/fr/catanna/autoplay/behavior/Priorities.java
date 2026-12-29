package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import fr.catanna.autoplay.combat.Herds;
import fr.catanna.autoplay.combat.Prowess;
import fr.catanna.autoplay.combat.Threats;
import fr.catanna.autoplay.combat.Weapons;
import fr.catanna.autoplay.items.Benches;
import fr.catanna.autoplay.items.Bunk;
import fr.catanna.autoplay.items.Hands;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.motion.Body;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Charted;
import fr.catanna.autoplay.world.Chronicle;
import fr.catanna.autoplay.world.Dimension;
import fr.catanna.autoplay.world.Geography;
import fr.catanna.autoplay.world.Marker;
import fr.catanna.autoplay.world.Realm;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Stopwatch;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

public final class Priorities {
    private static final float DETOUR_SECONDS = 15;
    private static final float PATIENCE_SECONDS = 75;
    private static final float COMMITTED_SECONDS = 30;
    private static final int FREE = -1;

    private final List<Behavior> behaviors;
    private final ToIntFunction<Self> belongings;
    private final Kit kit;
    private final Vigil vigil = new Vigil(PATIENCE_SECONDS);
    private final Overlay overlay;
    private final Statistics statistics;
    private double millis;
    private int active;
    private float detour;
    private final Rut rut = new Rut();
    private int committed = FREE;
    private float commitment;

    Priorities(List<Behavior> behaviors, ToIntFunction<Self> belongings, Kit kit) {
        this(behaviors, belongings, kit, new Heading());
    }

    private Priorities(List<Behavior> behaviors, ToIntFunction<Self> belongings, Kit kit, Heading heading) {
        this.behaviors = behaviors;
        this.belongings = belongings;
        this.kit = kit;
        overlay = kit == null ? null : new Overlay(kit, heading);
        statistics = kit == null ? null : new Statistics(kit);
        active = behaviors.size();
    }

    public static Priorities of(Shared shared, World world, Body body, Navigation legs, Voice voice, Marker marker,
                                Geography map) {
        SectionReader blocks = new SectionReader(world.getChunkStore());
        Chronicle records = new Chronicle(shared.memory().resolve(world.getName() + ".tsv"), shared.timer());
        Kit kit = new Kit(shared, blocks, legs, new Hands(body), new Benches(blocks, records), new Threats(),
            new Weapons(body), voice, marker, new Charted(new Realm(world), map.chart()), records);
        Dimension dimension = Dimension.of(world);
        if (!dimension.sealed() || dimension == Dimension.TEMPLE) {
            legs.hire(new Groundwork(kit));
        }
        if (dimension == Dimension.TEMPLE) {
            return new Priorities(List.of(new Daze(kit), new Tinker(kit), new Devotion(kit), new Wander(kit)), Satchel::weigh, kit);
        }
        if (dimension.foreign()) {
            return new Priorities(Delegation.of(kit, dimension), Satchel::weigh, kit);
        }
        Prospector prospector = new Prospector(kit);
        Litter litter = new Litter();
        Harvest harvest = new Harvest(kit, prospector, litter);
        Expedition expedition = new Expedition(kit, prospector);
        Workshop workshop = new Workshop(kit);
        Homecoming homecoming = new Homecoming(kit);
        Prowess prowess = new Prowess();
        Dread dread = new Dread();
        Caution caution = new Caution(kit, prowess, dread);
        Pickup pickup = new Pickup(kit, litter, caution);
        Stowage stowage = new Stowage(kit, workshop, homecoming, litter);
        Lantern lantern = new Lantern(kit, harvest);
        Strays strays = new Strays(kit, workshop, stowage.chests());
        Bunk bunk = new Bunk();
        Camp camp = new Camp(kit, bunk, pickup);
        Refuge refuge = new Refuge(kit, bunk, camp, workshop);
        Herds herds = new Herds();
        Trail trail = new Trail();
        Scavenge scavenge = new Scavenge(kit, caution, pickup);
        Hunt hunt = new Hunt(kit, herds, caution, scavenge);
        Shelter shelter = new Shelter(kit, bunk, camp, refuge, workshop,
            new NightShift(kit, harvest, expedition), new Bedding(kit, bunk, harvest, hunt));
        Stalk stalk = new Stalk(kit, hunt, trail, dread);
        Forage forage = new Forage(kit, hunt);
        Voyage voyage = new Voyage(kit, forage);
        Pilgrimage pilgrimage = new Pilgrimage(kit, voyage, new Commission(kit, stowage));
        Breach breach = new Breach(kit);
        Summons summons = new Summons(kit);
        Heading heading = new Heading();
        Bargain bargain = new Bargain(kit);
        Predicate<Self> occupied = self -> shared.behest().pending() || heading.midway(new Satchel(self, kit.stations())::count, System.nanoTime());
        Progression progression = new Progression(kit, harvest, expedition, workshop, homecoming, stowage, lantern,
            hunt, stalk, voyage, pilgrimage, new Adventures(kit, breach, summons), forage, heading, bargain, strays);
        Homestead homestead = new Homestead(kit, new Purveyor(kit, harvest, expedition, stowage, progression), stowage, voyage, heading, strays);
        pickup.yield(homestead::absorbed);
        return new Priorities(List.of(new Daze(kit), new Rescue(kit), new Quench(kit), new Lookout(kit, herds, trail, scavenge),
            new Unearth(kit), refuge, new Survival(kit, prowess), new Heal(kit),
            new Banquet(kit, breach, prowess),
            new Reclaim(kit, pickup), scavenge, new Looting(kit), new Foray(kit, herds, voyage, scavenge), lantern, harvest, workshop, expedition,
            homecoming, stowage, strays, new Sideline(shelter, self -> shared.behest().pending()), hunt, stalk, bargain, breach, summons, voyage.ferry(), pilgrimage, new Windfall(kit, expedition), voyage, pickup,
            new Sideline(new Farming(kit, harvest, workshop, voyage), occupied),
            new Sideline(new Gleaning(kit, harvest, voyage), occupied), new Sideline(homestead, occupied), progression,
            new Escape(kit),
            new Wander(kit)), Satchel::weigh, kit, heading);
    }

    public void act(float delta, Self self) {
        long start = System.nanoTime();
        choose(delta, self);
        if (overlay != null) {
            millis += ((System.nanoTime() - start) * 1e-6 - millis) * 0.1;
            overlay.refresh(delta, self, mode(), millis);
            statistics.track(delta, self, mode());
        }
    }

    private void choose(float delta, Self self) {
        detour -= delta;
        boolean waiting = active < behaviors.size() && behaviors.get(active).patient();
        int owned = belongings.applyAsInt(self);
        int gained = owned;
        for (Behavior behavior : behaviors) {
            gained = 31 * gained + behavior.progress();
        }
        rut.pass(delta, gained);
        commitment -= delta;
        committed = commitment > 0 ? committed : FREE;
        if (vigil.stalled(waiting ? 0 : delta, self.position(), owned)) {
            leave(self, "Bloque ici, change d'endroit");
        }
        for (int index = 0; index < behaviors.size(); index++) {
            Behavior behavior = behaviors.get(index);
            if ((detour > 0 || index < committed) && !behavior.essential()) {
                continue;
            }
            long start = System.nanoTime();
            boolean acted = behavior.act(delta, self);
            Stopwatch.lap(behavior.title(), start);
            if (!acted) {
                committed = index == committed ? FREE : committed;
                continue;
            }
            if (behavior.brief()) {
                return;
            }
            if (index < active && active < behaviors.size()) {
                behaviors.get(active).interrupt();
            }
            int previous = active;
            active = index;
            if (previous != index && previous < behaviors.size() && !behavior.relays()
                && !behaviors.get(previous).relays() && rut.turn(previous, index, self.position())) {
                escape(self, previous, index);
            }
            return;
        }
    }

    private void escape(Self self, int first, int second) {
        int urgent = Math.min(first, second);
        int hindered = Math.max(first, second);
        String loop = behaviors.get(urgent).title() + " / " + behaviors.get(hindered).title();
        if (!behaviors.get(urgent).essential()) {
            committed = hindered;
            commitment = COMMITTED_SECONDS;
            kit.voice().say(self, "Tourne en rond (" + loop + "), va au bout de " + behaviors.get(hindered).title());
        } else if (behaviors.get(urgent).resolve(self)) {
            kit.voice().say(self, "Tourne en rond (" + loop + "), s'engage a fond");
        } else {
            behaviors.get(hindered).abandon(self);
            leave(self, "Tourne en rond (" + loop + "), abandonne et s'en va");
        }
    }

    private void leave(Self self, String thought) {
        detour = DETOUR_SECONDS;
        committed = FREE;
        interrupt();
        kit.legs().avoidHeading();
        kit.legs().stop();
        kit.voice().say(self, thought);
    }

    public String mode() {
        return active < behaviors.size() ? behaviors.get(active).title() : "Repos";
    }

    public void interrupt() {
        behaviors.forEach(Behavior::interrupt);
        active = behaviors.size();
    }

    public void mourn(Self self, boolean robbed) {
        kit.threats().mourn(self.position());
        if (robbed) {
            Reclaim.record(kit, self);
        }
        behaviors.forEach(Behavior::mourn);
        interrupt();
    }
}
