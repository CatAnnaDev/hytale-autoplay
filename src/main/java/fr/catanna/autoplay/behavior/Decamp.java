package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.combat.Foe;
import fr.catanna.autoplay.items.Bunk;
import fr.catanna.autoplay.world.Chamber;
import fr.catanna.autoplay.world.Self;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3i;

final class Decamp {
    private static final double BASE_RANGE = 40;
    private static final double ALARM_RANGE = 10;
    private static final float SIEGE_SECONDS = 30;

    enum Stage {
        WATCH(SIEGE_SECONDS), BED(10), TORCH(4), PICKUP(6), GATE(30), DONE(0);

        final float seconds;

        Stage(float seconds) {
            this.seconds = seconds;
        }
    }

    private final Kit kit;
    private final Bunk bunk;
    private final Scavenge.Sweep sweep;
    private Stage stage = Stage.WATCH;
    private List<Vector3i> gate;
    private boolean moving;
    private float spent;

    Decamp(Kit kit, Bunk bunk, Scavenge.Sweep sweep) {
        this.kit = kit;
        this.bunk = bunk;
        this.sweep = sweep;
    }

    void reset() {
        if (stage == Stage.PICKUP) {
            sweep.drop();
        }
        stage = Stage.WATCH;
        spent = 0;
        gate = null;
    }

    boolean done() {
        return stage == Stage.DONE;
    }

    boolean advance(float delta, Self self, Chamber chamber, boolean closed) {
        boolean hunted = hunted(delta, self);
        if (hunted && !closed) {
            return false;
        }
        if (gate == null) {
            boolean housed = kit.records().deed().guards(chamber.bed());
            gate = housed ? List.of() : chamber.gate(kit.legs().terrain());
            Vector3i bench = kit.stations().locate(self, Annex.WORKBENCH);
            moving = !housed && (bench == null || self.position().distance(bench.x, bench.y, bench.z) > BASE_RANGE);
            kit.voice().say(self, moving ? "Reprend son lit et leve le camp" : "Laisse le lit a la base et sort de l'abri");
        }
        spent += delta;
        while (stage != Stage.DONE) {
            if (spent <= stage.seconds && work(delta, self, chamber, hunted)) {
                return true;
            }
            if (stage == Stage.PICKUP) {
                sweep.drop();
            }
            stage = Stage.values()[stage.ordinal() + 1];
            spent = 0;
        }
        return false;
    }

    private boolean work(float delta, Self self, Chamber chamber, boolean hunted) {
        return switch (stage) {
            case WATCH -> {
                if (hunted && !kit.hands().eat(delta, self)) {
                    kit.legs().rest(self);
                }
                yield hunted;
            }
            case BED -> moving && bunk.stands(self, chamber.bed()) && gather(delta, self, chamber.bed());
            case TORCH -> moving && kit.blocks().getBlock(chamber.post().x, chamber.post().y, chamber.post().z) != 0
                && gather(delta, self, chamber.post());
            case PICKUP -> moving && sweep.collect(delta, self, new Vector3d(
                chamber.foot().x + 0.5, chamber.foot().y, chamber.foot().z + 0.5));
            case GATE -> open(delta, self);
            case DONE -> false;
        };
    }

    private boolean open(float delta, Self self) {
        for (Vector3i brick : gate) {
            if (kit.legs().terrain().at(brick.x, brick.y, brick.z).solid()) {
                return gather(delta, self, brick);
            }
        }
        return false;
    }

    private boolean gather(float delta, Self self, Vector3i block) {
        kit.legs().stop();
        kit.legs().rest(self);
        kit.hands().gather(delta, self, block);
        return true;
    }

    private boolean hunted(float delta, Self self) {
        for (Foe foe : kit.threats().watch(delta, self)) {
            if (foe.hunting() && foe.distance() < ALARM_RANGE) {
                return true;
            }
        }
        return false;
    }
}
