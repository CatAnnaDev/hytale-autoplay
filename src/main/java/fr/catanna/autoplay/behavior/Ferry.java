package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Masonry;
import fr.catanna.autoplay.items.Memoirs;
import fr.catanna.autoplay.items.Pads;
import fr.catanna.autoplay.items.Plan;
import fr.catanna.autoplay.items.Planner;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.motion.Crossing;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Chronicle;
import fr.catanna.autoplay.world.Self;
import java.util.List;
import org.joml.Vector3i;

final class Ferry implements Behavior {
    private enum Phase { IDLE, BUILD, LINK, CROSS, LEAVE }

    private static final long GLANCE_NANOS = 1_000_000_000L;
    private static final long RETRY_NANOS = 300_000_000_000L;
    private static final double REACH = 4.5;
    private static final double LANDED = 8;
    private static final double SAME_BASE = 100;
    private static final double WORTHWHILE = 300;
    private static final float LIMIT_SECONDS = 120;
    private static final int MAX_CLICKS = 8;

    private final Kit kit;
    private final Gangway gangway;
    private Phase phase = Phase.IDLE;
    private Vector3i destination;
    private boolean crossing;
    private boolean opened;
    private float spent;
    private float limit;
    private int clicks;
    private long glancedAt = System.nanoTime();
    private long failedAt = glancedAt - RETRY_NANOS;

    Ferry(Kit kit) {
        this.kit = kit;
        gangway = new Gangway(kit);
    }

    Plan fare(Self self, Planner planner) {
        return Fare.plan(kit, self, planner);
    }

    boolean take(Self self, int x, int z) {
        if (System.nanoTime() - failedAt < RETRY_NANOS) {
            return false;
        }
        Crossing passage = Crossing.best(kit.records().places(Chronicle.PAD).stream()
            .map(place -> new Crossing(place, Pads.end(self, place))).filter(way -> way.to() != null).toList(),
            self.position(), x, z);
        if (passage != null) {
            begin(self, Phase.CROSS, passage.from(), passage.to(), true);
            gangway.approach(self);
            kit.voice().say(self, "Prend le teleporteur");
            return true;
        }
        Vector3i home = kit.records().places(Chronicle.PAD).stream()
            .filter(place -> Math.hypot(place.x - x, place.z - z) <= SAME_BASE).findFirst().orElse(null);
        return home != null && Math.hypot(self.position().x() - x, self.position().z() - z) > WORTHWHILE
            && build(self, home);
    }

    void walk(Self self, int x, int z) {
        Fare.walked(kit.records(), x, z, Math.hypot(self.position().x() - x, self.position().z() - z));
    }

    @Override
    public boolean act(float delta, Self self) {
        if (phase == Phase.IDLE && opened) {
            opened = false;
            Memoirs.close(self);
        }
        if (phase == Phase.IDLE && !glance(self)) {
            return false;
        }
        spent += delta;
        if (spent > limit) {
            fail(self);
            return false;
        }
        kit.marker().block(self, gangway.pad());
        switch (phase) {
            case BUILD -> build(delta, self);
            case LINK -> link(delta, self);
            case CROSS -> cross(delta, self);
            case LEAVE -> phase = gangway.leave(delta, self) ? Phase.IDLE : Phase.LEAVE;
            case IDLE -> {}
        }
        return phase != Phase.IDLE;
    }

    @Override
    public void interrupt() {
        if (phase != Phase.IDLE) {
            phase = Phase.IDLE;
            kit.legs().stop();
        }
    }

    private boolean glance(Self self) {
        long now = System.nanoTime();
        if (now - glancedAt < GLANCE_NANOS || now - failedAt < RETRY_NANOS || !self.settled()) {
            return false;
        }
        glancedAt = now;
        kit.records().prune(Chronicle.PAD, place -> Pads.gone(self, kit.blocks(), place));
        List<Vector3i> pads = kit.records().places(Chronicle.PAD);
        Vector3i near = kit.records().nearest(Chronicle.PAD, self.position(), Gangway.YARD);
        if (near != null) {
            Vector3i other = pads.stream().filter(place -> !place.equals(near)).findFirst().orElse(null);
            if (other == null || !Pads.near(self, near) || Pads.end(self, near) != null) {
                return false;
            }
            begin(self, Phase.LINK, near, other, false);
            return gangway.approach(self);
        }
        if (!pads.isEmpty() || Satchel.lacks(self, Pads.ITEM)) {
            return false;
        }
        Vector3i bench = kit.stations().locate(self, Pads.BENCH);
        return bench != null && self.position().distance(bench.x, bench.y, bench.z) <= Gangway.YARD && build(self, null);
    }

    private boolean build(Self self, Vector3i target) {
        if (Satchel.lacks(self, Pads.ITEM) || !Pads.room(self, 1)) {
            return false;
        }
        Vector3i site = Berth.find(kit, self);
        if (site == null) {
            return false;
        }
        begin(self, Phase.BUILD, site, target, target != null);
        kit.voice().say(self, "Pose un teleporteur");
        return true;
    }

    private void begin(Self self, Phase next, Vector3i place, Vector3i target, boolean cross) {
        phase = next;
        gangway.aim(place);
        destination = target;
        crossing = cross;
        opened = false;
        spent = 0;
        limit = LIMIT_SECONDS + (float) Gangway.away(self, place);
        clicks = 0;
    }

    private boolean near(float delta, Self self, double range) {
        Navigation.Progress progress = gangway.walk(delta, self, range);
        if (progress == Navigation.Progress.STUCK) {
            fail(self);
        }
        return progress == Navigation.Progress.ARRIVED;
    }

    private void build(float delta, Self self) {
        if (!near(delta, self, Gangway.CLOSE) || !gangway.paused(delta, self)) {
            return;
        }
        if (!Masonry.place(self, kit.blocks(), Pads.ITEM, gangway.pad())) {
            fail(self);
            return;
        }
        kit.records().remember(Chronicle.PAD, gangway.pad());
        if (destination == null) {
            phase = Phase.IDLE;
        } else {
            begin(self, Phase.LINK, gangway.pad(), destination, crossing);
        }
    }

    private void link(float delta, Self self) {
        if (destination.equals(Pads.end(self, gangway.pad()))) {
            begin(self, crossing ? Phase.CROSS : Phase.LEAVE, gangway.pad(), destination, crossing);
            return;
        }
        if (!near(delta, self, REACH) || !gangway.paused(delta, self)) {
            return;
        }
        if (!opened) {
            opened = Pads.open(self, kit.blocks(), gangway.pad());
        } else {
            opened = false;
            if (!Pads.choose(self, destination)) {
                Memoirs.close(self);
            }
        }
        if (++clicks > MAX_CLICKS) {
            fail(self);
        }
    }

    private void cross(float delta, Self self) {
        if (Gangway.away(self, destination) <= LANDED) {
            Vector3i origin = gangway.pad();
            boolean oneWay = Pads.near(self, destination) && Pads.end(self, destination) == null;
            begin(self, oneWay ? Phase.LINK : Phase.LEAVE, destination, origin, false);
            kit.legs().stop();
            return;
        }
        if (!near(delta, self, Gangway.CLOSE)) {
            return;
        }
        if (!gangway.press(delta, self)) {
            fail(self);
        }
    }

    private void fail(Self self) {
        failedAt = System.nanoTime();
        interrupt();
        kit.voice().say(self, "Teleporteur inutilisable, continue a pied");
    }
}
