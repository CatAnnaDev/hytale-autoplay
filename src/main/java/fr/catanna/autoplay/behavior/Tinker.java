package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Atlas;
import fr.catanna.autoplay.items.Contraptions;
import fr.catanna.autoplay.items.Laboratory;
import fr.catanna.autoplay.items.Memoirs;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.items.Tinkering;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Tally;
import org.joml.Vector3i;

final class Tinker implements Behavior {
    private static final double BULK = 1.6;
    private static final float THINK_SECONDS = 2;
    private static final float LOOK_SECONDS = 1;
    private static final float READ_SECONDS = 2.5f;
    private static final int MAX_FAILURES = 4;

    private enum Stage { THINK, WALK, WORK, PAY }

    private final Kit kit;
    private final Errand errand;
    private final Atlas atlas = new Atlas();
    private Stage stage = Stage.THINK;
    private Tinkering.Task task;
    private Vector3i site;
    private float clock;
    private boolean paid;
    private boolean counted;
    private int failures;

    Tinker(Kit kit) {
        this.kit = kit;
        errand = new Errand(kit, BULK);
    }

    @Override
    public boolean act(float delta, Self self) {
        if (!counted) {
            counted = true;
            kit.shared().tally().add(Tally.Count.TEMPLE_VISITS, 1);
        }
        clock += delta;
        return switch (stage) {
            case THINK -> think(self);
            case WALK -> walk(delta, self);
            case WORK -> work(self);
            case PAY -> pay(self);
        };
    }

    @Override
    public boolean patient() {
        return stage == Stage.WORK || stage == Stage.PAY;
    }

    @Override
    public void interrupt() {
        turn(Stage.THINK);
    }

    private boolean think(Self self) {
        if (clock < THINK_SECONDS || failures > MAX_FAILURES || !self.settled() || !kit.shared().almanac().isDone()) {
            return false;
        }
        clock = 0;
        Almanac almanac = kit.shared().almanac().join();
        task = Contraptions.next(self, almanac, new Satchel(self, kit.stations()));
        site = task == null ? null : atlas.nearest(self, almanac.laboratory().blocks(task),
            place -> kit.blocks().getFiller(place.x, place.y, place.z) == 0);
        if (site == null) {
            return false;
        }
        if (!errand.begin(self, site)) {
            failures++;
            return false;
        }
        kit.voice().say(self, "Labo gobelin : " + describe());
        turn(Stage.WALK);
        return true;
    }

    private boolean walk(float delta, Self self) {
        switch (errand.advance(delta, self)) {
            case MOVING -> {}
            case ARRIVED -> turn(Stage.WORK);
            case STUCK, SHUT -> finish(self, false);
        }
        return true;
    }

    private boolean work(Self self) {
        pose(self);
        switch (task) {
            case Tinkering.Task.Make make -> {
                if (clock >= Math.max(LOOK_SECONDS, make.formula().recipe().getTimeSeconds())) {
                    finish(self, kit.stations().craft(self, site, make.formula()));
                }
            }
            case Tinkering.Task.Repair repair -> {
                if (clock >= LOOK_SECONDS) {
                    Laboratory.unpack(self, repair.device());
                    paid = false;
                    turn(Stage.PAY);
                    if (!Memoirs.touch(self, site, BlockType.getAssetMap().getAsset(
                        kit.blocks().getBlock(site.x, site.y, site.z)))) {
                        finish(self, false);
                    }
                }
            }
        }
        return true;
    }

    private boolean pay(Self self) {
        pose(self);
        if (clock >= LOOK_SECONDS && !paid) {
            paid = true;
            if (!Laboratory.pay(self)) {
                kit.voice().note("Autoplay sees no repair page");
            }
        }
        if (clock >= READ_SECONDS) {
            Memoirs.close(self);
            finish(self, task instanceof Tinkering.Task.Repair repair && Laboratory.repaired(repair.device()));
        }
        return true;
    }

    private void finish(Self self, boolean done) {
        kit.voice().note("Autoplay lab " + (done ? "done: " : "failed: ") + describe());
        failures += done ? 0 : 1;
        kit.legs().stop();
        if (done) {
            String used = kit.hands().dress(self);
            kit.voice().say(self, used == null ? "Labo gobelin, fini : " + describe() : used);
        }
        turn(Stage.THINK);
        clock = done ? THINK_SECONDS : 0;
    }

    private void pose(Self self) {
        kit.legs().rest(self);
        kit.legs().face(self, site.x + 0.5, site.y + 0.5, site.z + 0.5);
    }

    private String describe() {
        return switch (task) {
            case Tinkering.Task.Repair repair -> "repare " + Names.pretty(repair.device().block());
            case Tinkering.Task.Make make -> "fabrique " + Names.pretty(make.formula().output());
        };
    }

    private void turn(Stage next) {
        stage = next;
        clock = 0;
    }
}
