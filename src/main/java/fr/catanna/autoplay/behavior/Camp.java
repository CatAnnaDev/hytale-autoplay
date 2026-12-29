package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.asset.type.blocktype.config.RotationTuple;
import fr.catanna.autoplay.items.Bunk;
import fr.catanna.autoplay.items.Masonry;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Chamber;
import fr.catanna.autoplay.world.Daylight;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import org.joml.Vector3d;
import org.joml.Vector3i;

final class Camp {
    private static final double SITE_RANGE = 14;
    private static final double CENTERED = 0.2;
    private static final float PLACE_SECONDS = 0.4f;
    private static final float CLAIM_SECONDS = 3;
    private static final float IDLE_SECONDS = 8;
    private static final int SNUG = 10;
    private static final int DIM = 3;

    private enum Task { SITE, BED, WALLS, LIGHT, NAP }

    private final Kit kit;
    private final Bunk bunk;
    private final Poise poise;
    private final Decamp decamp;
    private Chamber chamber;
    private Task task;
    private boolean building;
    private boolean claimed;
    private float idle;
    private float waited;

    Camp(Kit kit, Bunk bunk, Scavenge.Sweep sweep) {
        this.kit = kit;
        this.bunk = bunk;
        poise = new Poise(kit, PLACE_SECONDS);
        decamp = new Decamp(kit, bunk, sweep);
    }

    boolean pitch(Self self, int bricks) {
        chamber = null;
        return seek(self, Math.min(SNUG, bricks)) || bricks > SNUG && seek(self, bricks);
    }

    int shortage(Self self, Vector3i bed, int bricks) {
        Chamber around = around(bed);
        if (around.sealed(kit.legs().terrain())) {
            return 0;
        }
        int gaps = around.gaps(kit.legs().terrain());
        return gaps == Chamber.UNFIT ? Chamber.UNFIT : Math.max(0, gaps - bricks);
    }

    boolean board(Self self, Vector3i bed) {
        Chamber around = around(bed);
        Vector3i post = around.post();
        if (!around.holds(cell(self).x, cell(self).y, cell(self).z) && !kit.legs().stand(self.position(),
            step -> step.x() == post.x && step.y() == post.y && step.z() == post.z)) {
            return false;
        }
        chamber = around;
        return start();
    }

    Vector3i bed(Self self) {
        return housed(self) && bunk.stands(self, chamber.bed()) ? chamber.bed() : null;
    }

    boolean housed(Self self) {
        Vector3i here = cell(self);
        return chamber != null && chamber.holds(here.x, here.y, here.z);
    }

    boolean closed(Self self) {
        return housed(self) && chamber.sealed(kit.legs().terrain());
    }

    void adopt(Vector3i bed) {
        chamber = around(bed);
        building = false;
        decamp.reset();
    }

    void pause() {
        building = false;
    }

    boolean due(float delta, Self self) {
        if (chamber == null || building) {
            idle = 0;
            return false;
        }
        if (self.position().distance(chamber.bed().x + 0.5, chamber.bed().y, chamber.bed().z + 0.5) > Poise.REACH) {
            chamber = null;
            decamp.reset();
            return false;
        }
        idle += delta;
        return !Daylight.night(self) || idle > IDLE_SECONDS;
    }

    boolean leave(float delta, Self self) {
        if (decamp.advance(delta, self, chamber, closed(self))) {
            return true;
        }
        if (decamp.done()) {
            chamber = null;
            decamp.reset();
        }
        return false;
    }

    Navigation.Progress advance(float delta, Self self) {
        return switch (task) {
            case SITE -> settle(delta, self);
            case BED -> lay(delta, self);
            case WALLS -> wall(delta, self);
            case LIGHT -> light(delta, self);
            case NAP -> nap(delta, self);
        };
    }

    private boolean start() {
        task = Task.SITE;
        building = true;
        claimed = false;
        waited = 0;
        decamp.reset();
        poise.reset();
        return true;
    }

    private boolean seek(Self self, int bricks) {
        Terrain terrain = kit.legs().terrain();
        return kit.legs().stand(self.position(), step ->
            self.position().distance(step.x() + 0.5, step.y(), step.z() + 0.5) <= SITE_RANGE
                && Chamber.snuggest(terrain, step.x(), step.y(), step.z(), bricks) != null) && start();
    }

    private Navigation.Progress settle(float delta, Self self) {
        Vector3i goal = chamber == null ? cell(self) : chamber.post();
        if (!housed(self) || !cell(self).equals(goal)) {
            Navigation.Progress progress = housed(self) ? Navigation.Progress.ARRIVED : kit.legs().go(delta, self);
            if (progress == Navigation.Progress.MOVING || !self.settled()) {
                return Navigation.Progress.MOVING;
            }
            if (progress != Navigation.Progress.ARRIVED) {
                return progress;
            }
        }
        double dx = goal.x + 0.5 - self.position().x();
        double dz = goal.z + 0.5 - self.position().z();
        if (Math.hypot(dx, dz) > CENTERED) {
            kit.legs().nudge(delta, self, dx, dz);
            return Navigation.Progress.MOVING;
        }
        kit.legs().stop();
        if (chamber == null) {
            chamber = Chamber.snuggest(kit.legs().terrain(), goal.x, goal.y, goal.z, Masonry.bricks(self));
        }
        if (chamber == null) {
            return Navigation.Progress.STUCK;
        }
        task = bunk.stands(self, chamber.bed()) ? Task.WALLS : Task.BED;
        return Navigation.Progress.MOVING;
    }

    private Navigation.Progress lay(float delta, Self self) {
        if (!poise.ready(delta, self, chamber.bed())) {
            return Navigation.Progress.MOVING;
        }
        if (!Handicraft.secure(kit, self, Bunk.ITEM)
            || !Masonry.place(self, kit.blocks(), Bunk.ITEM, chamber.bed(), chamber.turn())
            || !around(chamber.bed()).equals(chamber)) {
            return Navigation.Progress.STUCK;
        }
        task = Task.WALLS;
        return Navigation.Progress.MOVING;
    }

    private Navigation.Progress wall(float delta, Self self) {
        if (chamber.sealed(kit.legs().terrain())) {
            task = Task.LIGHT;
            return Navigation.Progress.MOVING;
        }
        Vector3i brick = chamber.next(kit.legs().terrain());
        if (brick == null || !Masonry.holdBrick(self)
            || kit.threats().near(new Vector3d(brick.x + 0.5, brick.y, brick.z + 0.5), 1)) {
            return Navigation.Progress.STUCK;
        }
        if (poise.ready(delta, self, brick, glimpsed(self, brick)) && !Masonry.placeBrick(self, kit.blocks(), brick)) {
            return Navigation.Progress.STUCK;
        }
        return Navigation.Progress.MOVING;
    }

    private Navigation.Progress light(float delta, Self self) {
        Vector3i post = chamber.post();
        boolean wanted = kit.blocks().getBlock(post.x, post.y, post.z) == 0
            && Daylight.lamps(self, post.x, post.y + 1, post.z) <= DIM && Handicraft.secure(kit, self, Lantern.TORCH);
        boolean ready = wanted && poise.ready(delta, self, post);
        waited += delta;
        if (!wanted || ready || waited > CLAIM_SECONDS) {
            waited = 0;
            if (ready) {
                Masonry.place(self, kit.blocks(), Lantern.TORCH, post);
            }
            task = Task.NAP;
        }
        return Navigation.Progress.MOVING;
    }

    private Navigation.Progress nap(float delta, Self self) {
        waited += delta;
        if (waited > CLAIM_SECONDS) {
            return Navigation.Progress.STUCK;
        }
        if (!poise.ready(delta, self, chamber.bed())) {
            return Navigation.Progress.MOVING;
        }
        if (bunk.owned(self, chamber.bed())) {
            return bunk.lie(self, chamber.bed()) ? Navigation.Progress.ARRIVED : Navigation.Progress.STUCK;
        }
        if (!claimed) {
            claimed = true;
            waited = 0;
            bunk.claim(self, chamber.bed());
        }
        return Navigation.Progress.MOVING;
    }

    private boolean glimpsed(Self self, Vector3i brick) {
        double eye = self.position().y() + Self.EYE_HEIGHT;
        return self.position().distance(brick.x + 0.5, brick.y + 0.5 - Self.EYE_HEIGHT, brick.z + 0.5) <= Poise.REACH
            && kit.legs().terrain().glimpsed(self.position().x(), eye, self.position().z(), brick.x, brick.y, brick.z);
    }

    private Chamber around(Vector3i bed) {
        return Chamber.turned(bed,
            RotationTuple.get(kit.blocks().getRotationIndex(bed.x, bed.y, bed.z)).yaw().ordinal());
    }

    private static Vector3i cell(Self self) {
        return Mason.cell(self);
    }
}
