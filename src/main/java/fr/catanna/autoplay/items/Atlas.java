package fr.catanna.autoplay.items;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import fr.catanna.autoplay.world.Self;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import org.joml.Vector3i;

public final class Atlas {
    private static final int RINGS = 4;
    private static final double DEPTH_COST = 3;

    private static final class Best {
        Vector3i place;
        double score = Double.POSITIVE_INFINITY;
    }

    public Vector3i nearest(Self self, IntSet wanted, Predicate<Vector3i> suitable) {
        IntArrayList ids = new IntArrayList(wanted);
        Best best = new Best();
        int centerX = ChunkUtil.chunkCoordinate(self.position().x());
        int centerZ = ChunkUtil.chunkCoordinate(self.position().z());
        for (int ring = 0; ring <= RINGS; ring++) {
            double closest = Math.max(0, ring - 1) * (double) ChunkUtil.SIZE;
            if (best.place != null && closest * closest > best.score) {
                break;
            }
            for (int dx = -ring; dx <= ring; dx++) {
                int stride = Math.abs(dx) == ring ? 1 : Math.max(1, 2 * ring);
                for (int dz = -ring; dz <= ring; dz += stride) {
                    for (int level = 0; level < ChunkUtil.HEIGHT_SECTIONS; level++) {
                        search(self, ids, centerX + dx, level, centerZ + dz, suitable, best);
                    }
                }
            }
        }
        return best.place;
    }

    public List<Vector3i> within(Self self, IntSet wanted, double radius, int limit) {
        IntArrayList ids = new IntArrayList(wanted);
        List<Vector3i> found = new ArrayList<>();
        int fromX = ChunkUtil.chunkCoordinate(self.position().x() - radius);
        int toX = ChunkUtil.chunkCoordinate(self.position().x() + radius);
        int fromZ = ChunkUtil.chunkCoordinate(self.position().z() - radius);
        int toZ = ChunkUtil.chunkCoordinate(self.position().z() + radius);
        int fromLevel = Math.max(0, ChunkUtil.chunkCoordinate(self.position().y() - radius));
        int toLevel = Math.min(ChunkUtil.HEIGHT_SECTIONS - 1, ChunkUtil.chunkCoordinate(self.position().y() + radius));
        Predicate<Vector3i> collect = place -> {
            if (self.position().distanceSquared(place.x, place.y, place.z) < radius * radius) {
                found.add(place);
            }
            return false;
        };
        for (int x = fromX; x <= toX; x++) {
            for (int z = fromZ; z <= toZ; z++) {
                for (int level = fromLevel; level <= toLevel; level++) {
                    search(self, ids, x, level, z, collect, new Best());
                }
            }
        }
        found.sort(Comparator.comparingDouble(place -> self.position().distanceSquared(place.x, place.y, place.z)));
        return found.size() > limit ? found.subList(0, limit) : found;
    }

    private static void search(Self self, IntArrayList ids, int chunkX, int level, int chunkZ,
                               Predicate<Vector3i> suitable, Best best) {
        int baseX = chunkX * ChunkUtil.SIZE;
        int baseY = level * ChunkUtil.SIZE;
        int baseZ = chunkZ * ChunkUtil.SIZE;
        ChunkStore chunks = self.world().getChunkStore();
        Ref<ChunkStore> reference = chunks.getChunkSectionReferenceAtBlock(baseX, baseY, baseZ);
        BlockSection section = reference == null || !reference.isValid()
            ? null : chunks.getStore().getComponent(reference, BlockSection.getComponentType());
        if (section == null || !section.containsAny(ids)) {
            return;
        }
        section.find(ids, index -> {
            int x = baseX + ChunkUtil.xFromIndex(index);
            int y = baseY + ChunkUtil.yFromIndex(index);
            int z = baseZ + ChunkUtil.zFromIndex(index);
            double depth = y - self.position().y();
            double score = self.position().distanceSquared(x, y, z) + DEPTH_COST * depth * depth;
            if (score < best.score) {
                Vector3i place = new Vector3i(x, y, z);
                if (suitable.test(place)) {
                    best.place = place;
                    best.score = score;
                }
            }
        });
    }
}
