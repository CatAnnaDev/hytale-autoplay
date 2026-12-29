package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import fr.catanna.autoplay.items.Atlas;
import fr.catanna.autoplay.items.Goals;
import fr.catanna.autoplay.items.Toolkit;
import fr.catanna.autoplay.items.Tools;
import fr.catanna.autoplay.motion.PathFinder;
import fr.catanna.autoplay.world.Daylight;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.Vector3i;

final class Prospector {
    private static final double REACH = 4;
    private static final double PLANNED_REACH = 3.7;
    private static final double SUNKEN_FLOOR = 0.5;
    private static final double STANDING_MARGIN = 0.25;
    private static final double DANGER_RANGE = 21;
    private static final int SEARCH_RADIUS = 24;
    private static final int SEARCH_HEIGHT = 6;
    private static final int MAX_CANDIDATES = 128;
    private static final String WOOD = "Wood_";
    private static final String PLANT = "Plant_";
    private static final String TRUNK = "_Trunk";

    private final Kit kit;
    private final Terrain terrain;
    private final Atlas atlas = new Atlas();
    private final Set<Vector3i> refused = new HashSet<>();

    Prospector(Kit kit) {
        this.kit = kit;
        terrain = kit.legs().terrain();
    }

    static IntSet breakable(Self self, IntSet wanted, int limit) {
        IntSet able = new IntOpenHashSet();
        wanted.forEach(id -> {
            if (Tools.hits(self, BlockType.getAssetMap().getAsset(id)) <= limit) {
                able.add(id);
            }
        });
        return able;
    }

    Vector3i approach(Self self, IntSet wanted) {
        if (wanted.isEmpty()) {
            return null;
        }
        List<Vector3i> all = candidates(self, wanted);
        List<Vector3i> rooted = all.stream().filter(this::rooted).toList();
        List<Vector3i> slender = rooted.stream().filter(this::slender).toList();
        Vector3i found = choose(self, slender);
        if (found == null && slender.size() < rooted.size()) {
            found = choose(self, rooted);
        }
        return found != null || rooted.size() == all.size() ? found : choose(self, all);
    }

    private Vector3i choose(Self self, List<Vector3i> candidates) {
        if (candidates.isEmpty()) {
            return null;
        }
        Vector3i[] chosen = new Vector3i[1];
        boolean found = kit.legs().stand(self.position(), step -> {
            for (Vector3i candidate : candidates) {
                if (promising(step, candidate)) {
                    chosen[0] = candidate;
                    return true;
                }
            }
            return false;
        });
        return found ? chosen[0] : null;
    }

    List<Vector3i> cluster(Self self, IntSet wanted, Vector3i first, int most, double range) {
        return candidates(self, wanted).stream().filter(block -> !block.equals(first) && block.distance(first) <= range)
            .sorted(Comparator.comparingDouble(block -> block.distanceSquared(first))).limit(most).toList();
    }

    boolean approachAgain(Self self, Vector3i block) {
        return kit.legs().stand(self.position(), step -> promising(step, block));
    }

    boolean workable(Self self, Vector3i block) {
        return workable(self.position().x(), self.position().y(), self.position().z(), block, REACH);
    }

    boolean within(Self self, Vector3i block) {
        return Vector3d.distanceSquared(self.position().x(), self.position().y() + Self.EYE_HEIGHT,
            self.position().z(), block.x + 0.5, block.y + 0.5, block.z + 0.5) <= REACH * REACH;
    }

    boolean refuses(Vector3i block) {
        return refused.contains(block) || kit.records().deed().guards(block)
            || Toolkit.bears(kit.blocks(), block);
    }

    void refuse(Vector3i block) {
        refused.add(block);
    }

    private List<Vector3i> candidates(Self self, IntSet wanted) {
        Vector3dc position = self.position();
        int x = (int) Math.floor(position.x());
        int y = (int) Math.floor(position.y());
        int z = (int) Math.floor(position.z());
        List<Vector3i> found = new ArrayList<>();
        for (int dx = -SEARCH_RADIUS; dx <= SEARCH_RADIUS; dx++) {
            for (int dz = -SEARCH_RADIUS; dz <= SEARCH_RADIUS; dz++) {
                for (int dy = -SEARCH_HEIGHT; dy <= SEARCH_HEIGHT; dy++) {
                    if (!wanted.contains(kit.blocks().getBlock(x + dx, y + dy, z + dz))) {
                        continue;
                    }
                    Vector3i candidate = new Vector3i(x + dx, y + dy, z + dz);
                    if (exposed(candidate) && safe(candidate)) {
                        found.add(candidate);
                    }
                }
            }
        }
        found.sort(Comparator.comparingDouble(block -> block.distanceSquared(x, y, z)));
        return found.size() > MAX_CANDIDATES ? found.subList(0, MAX_CANDIDATES) : found;
    }

    private boolean promising(PathFinder.Step step, Vector3i block) {
        double x = step.x() + 0.5;
        double z = step.z() + 0.5;
        return workable(x, step.y() - SUNKEN_FLOOR, z, block, PLANNED_REACH)
            && workable(x, step.y(), z, block, PLANNED_REACH)
            && terrain.visibleAround(x, step.y() + Self.EYE_HEIGHT, z, STANDING_MARGIN, block.x, block.y, block.z);
    }

    private boolean workable(double x, double y, double z, Vector3i block, double reach) {
        double eyeY = y + Self.EYE_HEIGHT;
        return Vector3d.distanceSquared(x, eyeY, z, block.x + 0.5, block.y + 0.5, block.z + 0.5) <= reach * reach
            && terrain.glimpsed(x, eyeY, z, block.x, block.y, block.z);
    }

    static boolean trunk(int block) {
        BlockType type = BlockType.getAssetMap().getAsset(block);
        return type != null && type.getId().startsWith(WOOD) && type.getId().contains(TRUNK);
    }

    List<Vector3i> deposits(Self self, IntSet able, double range) {
        return atlas.within(self, able, range, MAX_CANDIDATES).stream().filter(this::safe).toList();
    }

    int blockAt(Vector3i block) {
        return kit.blocks().getBlock(block.x, block.y, block.z);
    }

    static Vector3i cell(Self self) {
        return new Vector3i((int) Math.floor(self.position().x()), (int) Math.floor(self.position().y()),
            (int) Math.floor(self.position().z()));
    }

    Vector3i survey(Self self, IntSet able, double range) {
        Predicate<Vector3i> suitable = place -> !refuses(place)
            && self.position().distance(place.x, place.y, place.z) <= range
            && !kit.threats().near(new Vector3d(place), DANGER_RANGE);
        Vector3i felled = grown(able)
            ? atlas.nearest(self, able, suitable.and(place -> Daylight.sunlit(self, place))) : null;
        return felled == null ? atlas.nearest(self, able, suitable) : felled;
    }

    static IntSet wild(IntSet blocks) {
        IntSet wild = new IntOpenHashSet(blocks);
        wild.removeIf(block -> !Toolkit.natural(BlockType.getAssetMap().getAsset(block).getId()));
        return wild;
    }

    static boolean grown(IntSet blocks) {
        return blocks.intStream().anyMatch(block -> {
            String name = BlockType.getAssetMap().getAsset(block).getId();
            return name.startsWith(WOOD) || name.startsWith(PLANT);
        });
    }

    static boolean ore(int block) {
        BlockType type = BlockType.getAssetMap().getAsset(block);
        return type != null && type.getId().startsWith(Goals.MINED);
    }

    boolean safe(Vector3i block) {
        return !refuses(block) && !kit.threats().near(new Vector3d(block), DANGER_RANGE);
    }

    private boolean rooted(Vector3i block) {
        if (!trunk(kit.blocks().getBlock(block.x, block.y, block.z))) {
            return true;
        }
        Vector3i below = new Vector3i(block.x, block.y - 1, block.z);
        return trunk(kit.blocks().getBlock(below.x, below.y, below.z))
            ? !exposed(below) || refused.contains(below) : terrain.at(below.x, below.y, below.z).solid();
    }

    private boolean slender(Vector3i block) {
        for (int side = 0; side < 9; side++) {
            int x = block.x + side / 3 - 1;
            int z = block.z + side % 3 - 1;
            if (side != 4 && trunk(kit.blocks().getBlock(x, block.y, z))
                && trunk(kit.blocks().getBlock(block.x, block.y, block.z))) {
                return false;
            }
        }
        return true;
    }

    boolean exposed(Vector3i block) {
        return open(block.x + 1, block.y, block.z) || open(block.x - 1, block.y, block.z)
            || open(block.x, block.y + 1, block.z) || open(block.x, block.y, block.z + 1)
            || open(block.x, block.y, block.z - 1)
            || open(block.x, block.y - 1, block.z) && ore(blockAt(block));
    }

    private boolean open(int x, int y, int z) {
        return terrain.at(x, y, z) == Terrain.Cell.OPEN;
    }
}
