package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import fr.catanna.autoplay.items.Masonry;
import fr.catanna.autoplay.items.Toolkit;
import fr.catanna.autoplay.items.Tools;
import fr.catanna.autoplay.motion.Crew;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.motion.Passage;
import fr.catanna.autoplay.world.Blueprint;
import fr.catanna.autoplay.world.Landmarks;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.Vector3i;

final class Groundwork implements Crew {
    private static final float SPARE_SECONDS = 4;
    private static final long LOCATE_NANOS = 20_000_000_000L;

    private record Bid(Toolkit tools, int bricks, List<Vector3dc> perils, Blueprint.Box home) implements Labor {
        @Override
        public double effort(int block) {
            return tools.effort(block);
        }

        @Override
        public boolean burdens(int block) {
            return Toolkit.burdens(block);
        }
    }

    private final Kit kit;
    private final Scaffold scaffold;
    private Passage current;
    private float left;
    private Vector3dc gate;
    private long locatedAt = System.nanoTime() - LOCATE_NANOS;

    Groundwork(Kit kit) {
        this.kit = kit;
        scaffold = new Scaffold(kit);
    }

    @Override
    public Labor appraise(Self self) {
        boolean builds = self.world().getGameplayConfig().getWorldConfig().isBlockPlacementAllowed();
        return new Bid(new Toolkit(self), builds ? Masonry.bricks(self) : 0, perils(self),
            kit.records().deed().box());
    }

    private List<Vector3dc> perils(Self self) {
        if (System.nanoTime() - locatedAt > LOCATE_NANOS) {
            locatedAt = System.nanoTime();
            Vector3i place = Landmarks.gate(self.world(), self.position());
            gate = place == null ? null : new Vector3d(place).add(0.5, 0, 0.5);
        }
        List<Vector3dc> perils = kit.threats().perils();
        if (gate == null) {
            return perils;
        }
        List<Vector3dc> all = new ArrayList<>(perils);
        all.add(gate);
        return all;
    }

    @Override
    public boolean work(float delta, Self self, Passage task) {
        if (!task.equals(current)) {
            current = task;
            left = task.kind() == Passage.Kind.DIG ? patience(self, task.cell()) : 0;
            scaffold.reset();
            kit.voice().note("Autoplay route %s at %d %d %d%s".formatted(task.kind(), task.cell().x, task.cell().y,
                task.cell().z, task.kind() == Passage.Kind.DIG ? quote(self, task.cell()) : ""));
        }
        return switch (task.kind()) {
            case DIG -> dig(delta, self, task.cell());
            case BRIDGE -> scaffold.bridge(delta, self, task.cell()) == Navigation.Progress.MOVING;
            case RAISE -> scaffold.raise(delta, self, task.cell()) == Navigation.Progress.MOVING;
            case FREE, BROKEN -> true;
        };
    }

    private boolean dig(float delta, Self self, Vector3i cell) {
        left -= delta;
        if (left < 0) {
            return false;
        }
        kit.legs().rest(self);
        kit.hands().gather(delta, self, cell);
        return true;
    }

    private String quote(Self self, Vector3i cell) {
        BlockType block = BlockType.getAssetMap().getAsset(kit.blocks().getBlock(cell.x, cell.y, cell.z));
        return block == null ? "" : ", %s in %.2f s".formatted(block.getId(), Tools.seconds(self, block));
    }

    private float patience(Self self, Vector3i cell) {
        BlockType block = BlockType.getAssetMap().getAsset(kit.blocks().getBlock(cell.x, cell.y, cell.z));
        int hits = block == null || Toolkit.owned(block.getId()) || Toolkit.bears(kit.blocks(), cell) ? Tools.IMPOSSIBLE : Tools.hits(self, block);
        return hits > Tools.MAX_HITS ? -1 : Tools.seconds(self, block) + SPARE_SECONDS;
    }
}
