package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Cargo;
import fr.catanna.autoplay.items.Chests;
import fr.catanna.autoplay.items.Reserves;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.items.Step;
import fr.catanna.autoplay.items.Thrift;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Daylight;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import org.joml.Vector3i;

final class Stowage implements Behavior {
    private static final int LOW = 4;
    private static final float INSTALL_SECONDS = 6;
    private static final float THINK_SECONDS = 1;
    private static final float REST_SECONDS = 45;
    private static final float HANDLE_SECONDS = 0.35f;
    private static final float LIMIT_SECONDS = 40;

    private enum Task { NONE, TRAVEL, OPEN, STORE, TAKE, DROP }

    private final Kit kit;
    private final Annex annex;
    private final Homecoming homecoming;
    private final Disposal disposal;
    private final Errand errand;
    private final Chests chests;
    private final Lodging lodging;
    private final Poise poise;
    private final Deque<Thrift.Holding> load = new ArrayDeque<>();
    private final Orders orders;
    private Task task = Task.NONE;
    private Vector3i place;
    private long thinkAt = System.nanoTime();
    private float spent;
    private int handled;

    Stowage(Kit kit, Workshop workshop, Homecoming homecoming, Litter litter) {
        this.kit = kit;
        annex = new Annex(kit, workshop);
        this.homecoming = homecoming;
        disposal = new Disposal(kit, litter);
        errand = new Errand(kit);
        chests = new Chests(kit.records());
        orders = new Orders(kit, chests);
        lodging = new Lodging(kit, chests, disposal);
        poise = new Poise(kit, HANDLE_SECONDS);
    }

    Reserves reserves(Self self, Satchel bag) {
        return new Reserves(bag, material -> chests.count(self, material),
            material -> chests.nearby(self, material));
    }

    boolean fetch(Self self, List<Step.Gather> wanted) {
        orders.set(wanted);
        return nextOrder(self);
    }

    Chests chests() {
        return chests;
    }

    @Override
    public boolean act(float delta, Self self) {
        if (task == Task.NONE) {
            if (System.nanoTime() < thinkAt || !self.settled() || !kit.shared().almanac().isDone()) {
                return false;
            }
            pause(THINK_SECONDS);
            if (Cargo.free(self) <= LOW) {
                return tidy(self);
            }
            place = lodging.chest(self);
            if (place != null) {
                return approach(self, "Met de cote a la base");
            }
            place = chests.armory(self);
            return place != null && approach(self, "Va s'equiper a son coffre");
        }
        spent += delta;
        if (spent > LIMIT_SECONDS && task != Task.TRAVEL) {
            chests.shun(place);
            interrupt();
            return true;
        }
        switch (task) {
            case TRAVEL -> travel(delta, self);
            case OPEN -> open(delta, self);
            case STORE -> store(delta, self);
            case TAKE -> take(delta, self);
            case DROP -> discard(delta, self);
            case NONE -> {}
        }
        return true;
    }

    @Override
    public void interrupt() {
        task = Task.NONE;
        load.clear();
        orders.clear();
        disposal.clear();
    }

    private boolean tidy(Self self) {
        sort(self, Thrift.Depot.NONE);
        if (disposal.pending() && !Daylight.outdoors(self, kit.legs().terrain())) {
            return dispose(self);
        }
        disposal.clear();
        place = chests.roomy(self);
        if (place != null) {
            annex.reset();
            return approach(self, "Sac presque plein, va ranger");
        }
        if (Cargo.free(self) == 0) {
            sort(self, Thrift.Depot.SACRIFICE);
            if (disposal.pending()) {
                return dispose(self);
            }
        }
        if (annex.install(self)) {
            pause(INSTALL_SECONDS);
            return true;
        }
        sort(self, Thrift.Depot.NONE);
        if (disposal.pending()) {
            return dispose(self);
        }
        pause(Cargo.free(self) == 0 ? THINK_SECONDS : REST_SECONDS);
        return Cargo.free(self) == 0 && homecoming.begin(self);
    }

    private boolean dispose(Self self) {
        task = Task.DROP;
        spent = 0;
        disposal.begin(self);
        kit.voice().say(self, "Sac presque plein, jette les gravats");
        return true;
    }

    private boolean approach(Self self, String thought) {
        if (!errand.begin(self, place)) {
            chests.shun(place);
            return false;
        }
        task = Task.TRAVEL;
        kit.voice().say(self, thought);
        return true;
    }

    private void travel(float delta, Self self) {
        Navigation.Progress progress = errand.advance(delta, self);
        if (progress == Navigation.Progress.MOVING) {
            return;
        }
        if (progress != Navigation.Progress.ARRIVED) {
            kit.voice().note("Autoplay cannot reach its chest at %d %d %d".formatted(place.x, place.y, place.z));
            if (!homecoming.begin(self)) {
                chests.shun(place);
                kit.legs().stop();
            }
            interrupt();
            return;
        }
        task = Task.OPEN;
        spent = 0;
        poise.reset();
    }

    private void open(float delta, Self self) {
        if (!poise.ready(delta, self, place)) {
            return;
        }
        String found = chests.equip(self, place);
        if (found != null) {
            kit.voice().say(self, "Prend au coffre " + Names.pretty(found));
        } else if (!chests.open(self, place) || orders.isEmpty() && !chests.own(place)) {
            interrupt();
        } else if (orders.isEmpty()) {
            sort(self, chests.depot(place));
            task = Task.STORE;
            handled = 0;
        } else {
            task = Task.TAKE;
        }
    }

    private void take(float delta, Self self) {
        if (!poise.ready(delta, self, place)) {
            return;
        }
        orders.serve(self, place);
        if (!nextOrder(self)) {
            interrupt();
        }
    }

    private boolean nextOrder(Self self) {
        return orders.next(self, found -> {
            place = found;
            return approach(self, "Va chercher au coffre");
        });
    }

    private void store(float delta, Self self) {
        if (!poise.ready(delta, self, place)) {
            return;
        }
        while (!load.isEmpty()) {
            if (chests.deposit(self, place, load.poll())) {
                handled++;
                return;
            }
        }
        kit.voice().say(self, "Range " + handled + " piles au coffre");
        if (disposal.pending()) {
            dispose(self);
            return;
        }
        if (handled == 0) {
            chests.shun(place);
        }
        interrupt();
    }

    private void discard(float delta, Self self) {
        if (disposal.pending()) {
            disposal.act(delta, self);
            return;
        }
        pause(Cargo.free(self) == 0 ? THINK_SECONDS : REST_SECONDS);
        interrupt();
    }

    private void pause(float seconds) {
        thinkAt = System.nanoTime() + (long) (seconds * 1e9);
    }

    private void sort(Self self, Thrift.Depot depot) {
        Sorting.sort(kit, self, depot, place != null && chests.lodge(place), chests.refuge(self) == null, load, disposal);
    }
}
