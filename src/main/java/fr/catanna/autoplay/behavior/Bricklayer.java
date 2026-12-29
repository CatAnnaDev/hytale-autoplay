package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import fr.catanna.autoplay.items.Tools;
import fr.catanna.autoplay.items.Trowel;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.motion.PathFinder;
import fr.catanna.autoplay.world.Blueprint;
import fr.catanna.autoplay.world.Deed;
import fr.catanna.autoplay.world.Grasp;
import fr.catanna.autoplay.world.Self;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3i;

final class Bricklayer {
    enum Outcome { WORKING, LACKING, DONE }

    private static final double CENTERED = 0.15;
    private static final float PLACE_SECONDS = 0.278f;
    private static final float SWEEP_SECONDS = 0.6f;
    private static final float WORK_SECONDS = 9;
    private static final float DIG_SECONDS = 22;
    private static final float WALK_SECONDS = 30;
    private static final int MAX_DETOURS = 3;

    private final Kit kit;
    private final Deed deed;
    private final WorldSite site;
    private final Foreman foreman;
    private final Draft draft;
    private Foreman.Job job;
    private boolean walking;
    private float spent;
    private float wait;
    private float sweep;
    private Foreman.Kind trade;
    private int detours;

    Bricklayer(Kit kit, Deed deed) {
        this.kit = kit;
        this.deed = deed;
        site = new WorldSite(kit, deed.props(), deed.relics());
        boolean repairing = deed.stage() == Deed.Stage.BUILT;
        foreman = new Foreman(kit.legs().terrain(), site, deed.house(), deed.props(), repairing);
        draft = new Draft(kit.legs().terrain(), site, deed.house(), deed.props(), repairing);
    }

    Foreman foreman() {
        return foreman;
    }

    boolean absorbed() {
        return sweep <= 0;
    }

    List<Blueprint.Piece> close() {
        List.copyOf(deed.props()).stream()
            .filter(prop -> !kit.legs().terrain().at(prop.x, prop.y, prop.z).solid()).forEach(deed::unprop);
        return new Foreman(kit.legs().terrain(), site, deed.house(), deed.props(), true).remaining();
    }

    void pause() {
        job = null;
    }

    Outcome advance(float delta, Self self) {
        wait -= delta;
        sweep -= delta;
        if (job == null) {
            kit.legs().rest(self);
            return self.settled() && sweep <= 0 ? choose(self) : Outcome.WORKING;
        }
        spent += delta;
        kit.marker().block(self, job.cell());
        kit.marker().digs(self, () -> draft.clearing(foreman));
        kit.marker().builds(self, () -> draft.missing(foreman));
        if (accomplished()) {
            if (!self.settled()) {
                return Outcome.WORKING;
            }
            finish();
            return choose(self);
        }
        if (walking) {
            walk(delta, self);
        } else if (spent > (job.kind() == Foreman.Kind.DIG ? DIG_SECONDS : WORK_SECONDS)) {
            abandon("too long");
        } else if (job.kind() == Foreman.Kind.RAISE && !self.settled()) {
            raise(self);
        } else if (within(self) || centered(delta, self)) {
            switch (job.kind()) {
                case DIG -> dig(delta, self);
                case LAY -> lay(delta, self);
                case RAISE -> kit.legs().hop(self);
                case LACK, DONE -> job = null;
            }
        }
        return Outcome.WORKING;
    }

    private Outcome choose(Self self) {
        site.count(self, deed.house());
        Vector3i here = here(self);
        PathFinder.Step me = new PathFinder.Step(here.x, here.y, here.z);
        Foreman.Job next = foreman.next(me);
        if (next.kind() == Foreman.Kind.LACK || next.kind() == Foreman.Kind.DONE) {
            return next.kind() == Foreman.Kind.LACK ? Outcome.LACKING : Outcome.DONE;
        }
        boolean dug = trade == Foreman.Kind.DIG && next.kind() != trade;
        trade = next.kind();
        if (dug) {
            sweep = SWEEP_SECONDS;
            return Outcome.WORKING;
        }
        job = next;
        spent = 0;
        walking = !me.equals(job.stand());
        detours = 0;
        if (walking && !route(me)) {
            abandon("no way");
        }
        return Outcome.WORKING;
    }

    private boolean route(PathFinder.Step me) {
        List<PathFinder.Step> way = foreman.way(me, job.stand());
        if (way != null) {
            kit.legs().follow(way);
        }
        return way != null;
    }

    private void walk(float delta, Self self) {
        if (within(self)) {
            arrive();
            return;
        }
        Navigation.Progress progress = kit.legs().go(delta, self);
        if (spent > WALK_SECONDS) {
            abandon("walks too long");
        } else if (progress != Navigation.Progress.MOVING && self.settled()) {
            Vector3i here = here(self);
            PathFinder.Step me = new PathFinder.Step(here.x, here.y, here.z);
            if (me.equals(job.stand())) {
                arrive();
            } else if (++detours > MAX_DETOURS || !route(me)) {
                abandon(progress.name());
            }
        }
    }

    private void arrive() {
        walking = false;
        spent = 0;
        kit.legs().stop();
    }

    private boolean within(Self self) {
        return self.settled() && Stance.holds(kit.legs().terrain(), self.position(), here(self), job);
    }

    private boolean centered(float delta, Self self) {
        double dx = job.stand().x() + 0.5 - self.position().x();
        double dz = job.stand().z() + 0.5 - self.position().z();
        if (Math.hypot(dx, dz) <= CENTERED) {
            return true;
        }
        kit.legs().nudge(delta, self, dx, dz);
        return false;
    }

    private void dig(float delta, Self self) {
        Vector3i cell = job.cell();
        BlockType block = BlockType.getAssetMap().getAsset(kit.blocks().getBlock(cell.x, cell.y, cell.z));
        if (block == null || Tools.hits(self, block) > Tools.MAX_HITS) {
            abandon("no tool");
            return;
        }
        kit.legs().rest(self);
        kit.hands().gather(delta, self, cell);
    }

    private void lay(float delta, Self self) {
        kit.legs().rest(self);
        Grasp.Face face = Grasp.anchor(kit.legs().terrain(), self.position().x(),
            self.position().y() + Self.EYE_HEIGHT, self.position().z(), job.cell(), Poise.REACH);
        if (face == null) {
            kit.legs().nudge(delta, self, job.stand().x() + 0.5 - self.position().x(),
                job.stand().z() + 0.5 - self.position().z());
            return;
        }
        Vector3d point = face.point();
        kit.legs().face(self, point.x, point.y, point.z);
        if (wait > 0 || !Poise.aimed(self, point)) {
            return;
        }
        wait = PLACE_SECONDS;
        Blueprint.Piece piece = job.piece();
        Vector3i cell = job.cell();
        if (!Trowel.lay(self, kit.blocks(), piece.item(), cell, piece.rotation(), face.normal())) {
            abandon("refused");
        } else if (kit.blocks().getRotationIndex(cell.x, cell.y, cell.z) != piece.rotation()) {
            kit.voice().note("Autoplay laid %s at %d %d %d turned %d instead of %d".formatted(piece.item(), cell.x,
                cell.y, cell.z, kit.blocks().getRotationIndex(cell.x, cell.y, cell.z), piece.rotation()));
        }
    }

    private void raise(Self self) {
        Vector3i cell = job.cell();
        kit.legs().face(self, cell.x + 0.5, cell.y, cell.z + 0.5);
        if (self.position().y() >= cell.y + 1) {
            deed.prop(cell);
            if (!Trowel.lay(self, kit.blocks(), Blueprint.ANY, cell, 0, new Vector3i(0, 1, 0))) {
                abandon("refused");
            }
        }
    }

    private boolean accomplished() {
        Vector3i cell = job.cell();
        return switch (job.kind()) {
            case DIG -> site.at(cell) != Grounds.Ground.LOOSE;
            case LAY -> site.matches(job.piece());
            case RAISE -> kit.legs().terrain().at(cell.x, cell.y, cell.z).solid();
            case LACK, DONE -> true;
        };
    }

    private void finish() {
        if (job.kind() == Foreman.Kind.DIG) {
            deed.unprop(job.cell());
        }
        job = null;
    }

    private void abandon(String reason) {
        kit.voice().note("Autoplay gives up %s at %d %d %d, %s".formatted(
            job.kind(), job.cell().x, job.cell().y, job.cell().z, reason));
        foreman.fail(job);
        job = null;
        kit.legs().stop();
    }

    private Vector3i here(Self self) {
        return Stance.foot(kit.legs().terrain(), self.position());
    }
}
