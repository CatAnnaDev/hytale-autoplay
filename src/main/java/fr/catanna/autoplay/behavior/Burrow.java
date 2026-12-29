package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import fr.catanna.autoplay.items.Endurance;
import fr.catanna.autoplay.items.Masonry;
import fr.catanna.autoplay.items.Tools;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.motion.PathFinder;
import fr.catanna.autoplay.motion.Tunnel;
import fr.catanna.autoplay.world.Self;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3i;

final class Burrow {
    private static final double HIT_COST = 0.6;
    private static final double REACH = 3.8;
    private static final int AHEAD = 3;
    private static final int STRETCH = 12;

    private final Kit kit;
    private final Scaffold scaffold;
    private List<PathFinder.Step> steps;
    private int cursor;
    private int stride;
    private boolean stepping;
    private int toll;
    private PathFinder.Step origin;

    Burrow(Kit kit) {
        this.kit = kit;
        scaffold = new Scaffold(kit);
    }

    boolean towards(Self self, Vector3i target) {
        return start(self, tunnel(self).dig(here(self), target));
    }

    Vector3i nearest(Self self, List<Vector3i> targets, double most) {
        Tunnel.Reach reach = tunnel(self).cheapest(here(self), targets, most);
        if (reach == null || Endurance.strikes(self) < Endurance.roundTrip(toll(self, reach.steps()))) {
            return null;
        }
        start(self, reach.steps());
        return reach.target();
    }

    boolean into(Self self, Vector3i cell) {
        return start(self, tunnel(self).enter(here(self), cell));
    }

    boolean outwards(Self self, int distance) {
        return start(self, tunnel(self).leave(here(self), distance));
    }

    int toll() {
        return toll;
    }

    boolean active() {
        return steps != null;
    }

    String whereabouts(Self self) {
        return steps == null || cursor >= steps.size() ? "no tunnel"
            : "from %s to %s, step %d/%d".formatted(here(self), steps.get(cursor), cursor, steps.size());
    }

    boolean beside(Self self, Vector3i block) {
        return Tunnel.faces(here(self), block);
    }

    void drop() {
        steps = null;
    }

    Navigation.Progress advance(float delta, Self self) {
        if (cursor >= steps.size()) {
            return Navigation.Progress.ARRIVED;
        }
        kit.marker().digs(self, () -> work(true));
        kit.marker().builds(self, () -> work(false));
        if (!stepping) {
            int end = cursor;
            while (end < steps.size() && end - cursor < STRETCH) {
                PathFinder.Step from = end == 0 ? origin : steps.get(end - 1);
                PathFinder.Step next = steps.get(end);
                Vector3i rock = rock(from, next);
                if (rock != null && (end == cursor || end - cursor < AHEAD && within(self, rock)
                    && !Tunnel.carries(origin, steps, cursor, end, rock))) {
                    gather(delta, self, rock);
                    return Navigation.Progress.MOVING;
                }
                Vector3i floor = Tunnel.floor(next);
                boolean paved = kit.legs().terrain().at(floor.x, floor.y, floor.z).solid();
                if (rock == null && !paved && end == cursor) {
                    return Tunnel.rises(from, next)
                        ? scaffold.raise(delta, self, floor) : scaffold.bridge(delta, self, floor);
                }
                if (rock != null || !paved) {
                    break;
                }
                end++;
            }
            scaffold.reset();
            stepping = true;
            stride = end;
            kit.legs().follow(steps.subList(cursor, end));
        }
        Navigation.Progress progress = kit.legs().go(delta, self);
        if (progress == Navigation.Progress.ARRIVED) {
            if (self.settled()) {
                cursor = stride;
                stepping = false;
            }
            return Navigation.Progress.MOVING;
        }
        return progress;
    }

    private List<Vector3i> work(boolean digging) {
        List<Vector3i> cells = new ArrayList<>();
        for (int step = cursor; step < steps.size(); step++) {
            PathFinder.Step next = steps.get(step);
            for (Vector3i cell : digging ? Tunnel.openings(step == 0 ? origin : steps.get(step - 1), next)
                : List.of(Tunnel.floor(next))) {
                if (kit.legs().terrain().at(cell.x, cell.y, cell.z).solid() == digging) {
                    cells.add(cell);
                }
            }
        }
        return cells;
    }

    private Vector3i rock(PathFinder.Step from, PathFinder.Step to) {
        for (Vector3i cell : Tunnel.openings(from, to)) {
            if (kit.legs().terrain().at(cell.x, cell.y, cell.z).solid()) {
                return cell;
            }
        }
        return null;
    }

    private boolean within(Self self, Vector3i cell) {
        double eyeY = self.position().y() + Self.EYE_HEIGHT;
        return self.position().distanceSquared(cell.x + 0.5, cell.y + 0.5 - Self.EYE_HEIGHT, cell.z + 0.5) < REACH * REACH
            && kit.legs().terrain().glimpsed(self.position().x(), eyeY, self.position().z(), cell.x, cell.y, cell.z);
    }

    void gather(float delta, Self self, Vector3i block) {
        kit.legs().stop();
        kit.legs().rest(self);
        kit.hands().gather(delta, self, block);
    }

    private boolean start(Self self, List<PathFinder.Step> found) {
        steps = found;
        toll = found == null ? 0 : toll(self, found);
        cursor = 0;
        stepping = false;
        origin = here(self);
        scaffold.reset();
        return found != null;
    }

    private int toll(Self self, List<PathFinder.Step> path) {
        int total = 0;
        PathFinder.Step from = here(self);
        for (PathFinder.Step step : path) {
            for (Vector3i cell : Tunnel.openings(from, step)) {
                if (kit.legs().terrain().at(cell.x, cell.y, cell.z).solid()) {
                    total += hits(self, cell.x, cell.y, cell.z);
                }
            }
            from = step;
        }
        return total;
    }

    private int hits(Self self, int x, int y, int z) {
        return Tools.hits(self, BlockType.getAssetMap().getAsset(kit.blocks().getBlock(x, y, z)));
    }

    private Tunnel tunnel(Self self) {
        Int2IntOpenHashMap known = new Int2IntOpenHashMap();
        return new Tunnel(kit.legs().terrain(), (x, y, z) -> {
            int hits = known.computeIfAbsent(kit.blocks().getBlock(x, y, z),
                block -> Tools.hits(self, BlockType.getAssetMap().getAsset(block)));
            return hits > Tools.MAX_HITS ? Double.POSITIVE_INFINITY : hits * HIT_COST;
        }, Masonry.bricks(self));
    }

    private static PathFinder.Step here(Self self) {
        return new PathFinder.Step((int) Math.floor(self.position().x()),
            (int) Math.floor(self.position().y() + 0.2), (int) Math.floor(self.position().z()));
    }
}
