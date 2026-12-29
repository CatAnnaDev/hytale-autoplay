package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import fr.catanna.autoplay.items.Masonry;
import fr.catanna.autoplay.items.Tools;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.motion.PathFinder;
import fr.catanna.autoplay.world.Cocoon;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3i;

final class Mason {
    static final int MAX_WALLS = 9;
    private static final double SITE_RANGE = 14;
    private static final double CENTERED = 0.2;
    private static final float PLACE_SECONDS = 0.4f;

    private enum Task { SITE, PIT, WALL }

    private final Kit kit;
    private final Refuge refuge;
    private final Poise poise;
    private Task task;
    private int bottom;

    Mason(Kit kit, Refuge refuge) {
        this.kit = kit;
        this.refuge = refuge;
        poise = new Poise(kit, PLACE_SECONDS);
    }

    boolean begin(Self self, int bricks) {
        task = Task.SITE;
        return bricks > 0 && kit.legs().stand(self.position(), step ->
            self.position().distance(step.x() + 0.5, step.y(), step.z() + 0.5) <= SITE_RANGE
                && (wallable(step.x(), step.y(), step.z(), bricks) || diggable(self, step)));
    }

    boolean started() {
        return task != Task.SITE;
    }

    Navigation.Progress advance(float delta, Self self) {
        return switch (task) {
            case SITE -> settle(delta, self);
            case PIT -> dig(delta, self);
            case WALL -> build(delta, self);
        };
    }

    private boolean wallable(int x, int y, int z, int bricks) {
        List<Vector3i> missing = Cocoon.missing(kit.legs().terrain(), x, y, z);
        return missing != null && missing.size() <= bricks;
    }

    private boolean diggable(Self self, PathFinder.Step step) {
        if (!Cocoon.pit(kit.legs().terrain(), step.x(), step.y(), step.z())) {
            return false;
        }
        for (int depth = 1; depth <= Cocoon.DEPTH; depth++) {
            BlockType block = BlockType.getAssetMap().getAsset(
                kit.blocks().getBlock(step.x(), step.y() - depth, step.z()));
            if (block.getBench() != null || Tools.hits(self, block) > Tools.MAX_HITS) {
                return false;
            }
        }
        return true;
    }

    private Navigation.Progress settle(float delta, Self self) {
        Navigation.Progress progress = kit.legs().go(delta, self);
        if (progress == Navigation.Progress.MOVING || !self.settled()) {
            return Navigation.Progress.MOVING;
        }
        if (progress != Navigation.Progress.ARRIVED) {
            return progress;
        }
        Vector3i here = cell(self);
        double dx = here.x + 0.5 - self.position().x();
        double dz = here.z + 0.5 - self.position().z();
        if (Math.hypot(dx, dz) > CENTERED) {
            kit.legs().nudge(delta, self, dx, dz);
            return Navigation.Progress.MOVING;
        }
        kit.legs().stop();
        poise.reset();
        bottom = here.y - Cocoon.DEPTH;
        task = wallable(here.x, here.y, here.z, Masonry.bricks(self)) ? Task.WALL : Task.PIT;
        return Navigation.Progress.MOVING;
    }

    private Navigation.Progress dig(float delta, Self self) {
        Vector3i here = cell(self);
        if (!self.settled()) {
            return Navigation.Progress.MOVING;
        }
        if (here.y <= bottom) {
            task = Task.WALL;
            return Navigation.Progress.MOVING;
        }
        Vector3i below = new Vector3i(here.x, here.y - 1, here.z);
        if (kit.legs().terrain().at(below.x, below.y, below.z) != Terrain.Cell.SOLID) {
            return Navigation.Progress.STUCK;
        }
        kit.hands().gather(delta, self, below);
        return Navigation.Progress.MOVING;
    }

    private Navigation.Progress build(float delta, Self self) {
        Vector3i here = cell(self);
        List<Vector3i> missing = Cocoon.missing(kit.legs().terrain(), here.x, here.y, here.z);
        if (missing == null) {
            return Navigation.Progress.STUCK;
        }
        if (missing.isEmpty()) {
            return Navigation.Progress.ARRIVED;
        }
        Vector3i wall = missing.getFirst();
        if (!Masonry.holdBrick(self) || kit.threats().near(new Vector3d(wall.x + 0.5, wall.y, wall.z + 0.5), 1)) {
            return Navigation.Progress.STUCK;
        }
        if (poise.ready(delta, self, wall)) {
            if (!Masonry.placeBrick(self, kit.blocks(), wall)) {
                return Navigation.Progress.STUCK;
            }
            refuge.remember(wall);
        }
        return Navigation.Progress.MOVING;
    }

    static Vector3i cell(Self self) {
        return new Vector3i((int) Math.floor(self.position().x()), (int) Math.floor(self.position().y() + 0.2),
            (int) Math.floor(self.position().z()));
    }
}
