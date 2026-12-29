package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.builtin.crafting.component.CraftingManager;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Bill;
import fr.catanna.autoplay.items.Carpentry;
import fr.catanna.autoplay.items.Masonry;
import fr.catanna.autoplay.items.Planner;
import fr.catanna.autoplay.items.Reserves;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.motion.Itinerary;
import fr.catanna.autoplay.world.Blueprint.Piece;
import fr.catanna.autoplay.world.Daylight;
import fr.catanna.autoplay.world.Deed;
import fr.catanna.autoplay.world.Self;
import java.util.List;
import org.joml.Vector3i;

final class Homestead implements Behavior {
    private static final float THINK_SECONDS = 1;
    private static final float SURVEY_SECONDS = 60;
    private static final float SHORTAGE_SECONDS = 90;
    private static final float INSPECTION_SECONDS = 300;
    private static final double INSPECTION_RANGE = 40;
    private static final int MAX_STARVED = 3;
    private static final int RETRY_INSPECTIONS = 4;
    private static final double TOLERATED = 0.1;

    private final Kit kit;
    private final Purveyor purveyor;
    private final Stowage stowage;
    private final Voyage voyage;
    private final Heading heading;
    private final Architect architect;
    private final Removal removal;
    private final Renewal renewal;
    private final Shortages shortages = new Shortages();
    private List<Piece> accepted = List.of();
    private Bricklayer bricklayer;
    private boolean working;
    private boolean paused;
    private boolean pledged;
    private int starved;
    private int inspections;
    private float untilThought;

    Homestead(Kit kit, Purveyor purveyor, Stowage stowage, Voyage voyage, Heading heading, Strays strays) {
        this.kit = kit;
        this.purveyor = purveyor;
        this.stowage = stowage;
        this.voyage = voyage;
        this.heading = heading;
        architect = new Architect(kit);
        removal = new Removal(kit, stowage.chests());
        renewal = new Renewal(kit, architect, removal, purveyor, strays, voyage);
    }

    @Override
    public boolean act(float delta, Self self) {
        untilThought -= delta;
        if (working) {
            return pledged = work(delta, self);
        }
        if (removal.busy()) {
            return pledged = Heal.sturdy(kit, self) && removal.advance(delta, self);
        }
        if (untilThought > 0 || !self.settled()) {
            return pledged;
        }
        return pledged = kit.shared().almanac().isDone() && decide(self);
    }

    boolean absorbed() {
        return working && bricklayer.absorbed();
    }

    private boolean decide(Self self) {
        if (!self.world().getGameplayConfig().getWorldConfig().isBlockPlacementAllowed()) {
            return false;
        }
        untilThought = THINK_SECONDS;
        Almanac almanac = kit.shared().almanac().join();
        Satchel bag = new Satchel(self, kit.stations());
        Reserves reserves = stowage.reserves(self, bag);
        return switch (kit.records().deed().stage()) {
            case NONE -> found(self, almanac, bag, reserves);
            case OPEN, GROWING -> spare(self, almanac, bag, reserves) && build(self, almanac, bag, reserves);
            case BUILT -> inspect(self, almanac, bag, reserves);
        };
    }

    private boolean spare(Self self, Almanac almanac, Satchel bag, Reserves reserves) {
        Leisure leisure = Leisure.of(kit, self, almanac, bag, reserves, voyage.active());
        boolean free = kit.records().deed().stage() == Deed.Stage.GROWING ? leisure.eager() : leisure.continues();
        if (!paused && !free) {
            kit.voice().note("Autoplay leaves its house for later, " + leisure);
        }
        paused = !free;
        heading.hinder(paused ? leisure.obstacle() : "");
        return !paused;
    }

    @Override
    public void interrupt() {
        working = false;
        removal.interrupt();
        if (bricklayer != null) {
            bricklayer.pause();
        }
    }

    private boolean work(float delta, Self self) {
        if (Daylight.night(self) || !Heal.sturdy(kit, self)) {
            interrupt();
            return false;
        }
        switch (bricklayer.advance(delta, self)) {
            case WORKING -> {}
            case LACKING -> {
                interrupt();
                if (++starved >= MAX_STARVED) {
                    starved = 0;
                    untilThought = SHORTAGE_SECONDS;
                }
            }
            case DONE -> complete(self);
        }
        return working || untilThought <= 0;
    }

    private boolean found(Self self, Almanac almanac, Satchel bag, Reserves reserves) {
        String trial = architect.trial();
        Leisure leisure = Leisure.of(kit, self, almanac, bag, reserves, voyage.active());
        heading.hinder(leisure.obstacle());
        if (trial == null ? !leisure.begins() : !leisure.continues()) {
            untilThought = SHORTAGE_SECONDS / 6;
            return trial == null && leisure.eager() && prepare(self, almanac, reserves, leisure);
        }
        boolean settled = architect.found(self, almanac, reserves, trial);
        untilThought = settled ? 0 : architect.exhausted() ? SURVEY_SECONDS : THINK_SECONDS;
        return settled;
    }

    private boolean prepare(Self self, Almanac almanac, Reserves reserves, Leisure leisure) {
        Vector3i bench = leisure.strayed() ? kit.stations().locate(self, Annex.WORKBENCH) : null;
        return purveyor.stock(self, almanac, reserves, leisure)
            || bench != null && approach(self, bench, "Rentre batir sa maison");
    }

    private boolean approach(Self self, Vector3i place, String thought) {
        voyage.travel(self, new Itinerary.Waypoint(place.x, place.z), "son chantier");
        kit.voice().say(self, thought);
        return true;
    }

    private boolean inspect(Self self, Almanac almanac, Satchel bag, Reserves reserves) {
        Deed deed = kit.records().deed();
        Vector3i corner = deed.box().min();
        Leisure leisure = Leisure.of(kit, self, almanac, bag, reserves, voyage.active());
        if (self.position().distance(corner.x, corner.y, corner.z) > INSPECTION_RANGE || !leisure.continues()) {
            return false;
        }
        boolean retry = !accepted.isEmpty() && ++inspections % RETRY_INSPECTIONS == 0;
        if (retry || !builder().foreman().remaining().equals(accepted) || !deed.props().isEmpty()) {
            return build(self, almanac, bag, reserves);
        }
        untilThought = INSPECTION_SECONDS;
        return leisure.eager() && improve(self, almanac, reserves, leisure.tier());
    }

    private boolean improve(Self self, Almanac almanac, Reserves reserves, int tier) {
        Renewal.Outcome outcome = renewal.pursue(self, almanac, reserves, tier);
        if (outcome == Renewal.Outcome.REDRAWN) {
            bricklayer = null;
            accepted = List.of();
        }
        untilThought = outcome == Renewal.Outcome.NOTHING ? INSPECTION_SECONDS : THINK_SECONDS;
        return outcome == Renewal.Outcome.REDRAWN || outcome == Renewal.Outcome.BUSY;
    }

    private boolean build(Self self, Almanac almanac, Satchel bag, Reserves reserves) {
        Bill bill = Bill.of(builder().foreman().remaining());
        Carpentry lore = new Carpentry(almanac, List.copyOf(bill.items().keySet()),
            (material, item) -> item.endsWith("_Planks") && CraftingManager.matches(material, new ItemStack(item)));
        Bill.Order order = bill.next(lore, new Planner(lore, reserves), reserves, Masonry.bricks(self), shortages.barred());
        if (order != null) {
            if (order.plan() != null && purveyor.procure(self, almanac, reserves, order.plan())) {
                shortages.met(order.item());
                starved = 0;
                return true;
            }
            return shortage(self, order.item());
        }
        if (stowage.fetch(self, bill.carry(bag))) {
            return true;
        }
        Vector3i corner = kit.records().deed().box().min();
        if (self.position().distance(corner.x, corner.y, corner.z) > INSPECTION_RANGE) {
            untilThought = SHORTAGE_SECONDS / 6;
            return approach(self, corner, "Rejoint le chantier de sa maison");
        }
        working = true;
        kit.voice().say(self, kit.records().deed().stage() == Deed.Stage.BUILT ? "Repare sa maison"
            : "Construit sa maison");
        return true;
    }

    private boolean shortage(Self self, String item) {
        boolean optional = kit.records().deed().house().pieces().stream()
            .anyMatch(piece -> piece.fitting() && piece.item().equals(item));
        Shortages.Remedy remedy = shortages.miss(item, optional);
        if (remedy == Shortages.Remedy.OMIT) {
            builder().foreman().omit(item);
            kit.voice().say(self, "Maison : se passe de " + Names.pretty(item));
        } else if (remedy == Shortages.Remedy.REPLACE && architect.replace(item, builder().foreman().remaining())) {
            bricklayer = null;
        } else {
            kit.voice().note("Autoplay lacks %s for its house".formatted(item));
            untilThought = SHORTAGE_SECONDS;
        }
        return false;
    }

    private void complete(Self self) {
        Deed deed = kit.records().deed();
        List<Piece> left = bricklayer.close();
        kit.voice().say(self, left.isEmpty() ? "Maison terminee, c'est sa base" : "Maison : il manque " + left.size() + " blocs");
        kit.voice().note("Autoplay house done, %d pieces left, %d props left".formatted(
            left.size(), deed.props().size()));
        left.stream().limit(10).forEach(piece -> kit.voice().note("Autoplay house lacks " + piece));
        if (left.size() <= deed.house().pieces().size() * TOLERATED) {
            deed.mark(Deed.Stage.BUILT);
            architect.finish();
            accepted = left;
        }
        shortages.clear();
        bricklayer = null;
        working = false;
        starved = 0;
        untilThought = INSPECTION_SECONDS;
    }

    private Bricklayer builder() {
        if (bricklayer == null) {
            bricklayer = new Bricklayer(kit, kit.records().deed());
        }
        return bricklayer;
    }
}
