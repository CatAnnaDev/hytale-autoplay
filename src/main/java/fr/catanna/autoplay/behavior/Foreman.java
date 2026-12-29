package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.motion.PathFinder;
import fr.catanna.autoplay.motion.PathFinder.Step;
import fr.catanna.autoplay.world.Blueprint;
import fr.catanna.autoplay.world.Blueprint.Piece;
import fr.catanna.autoplay.world.Terrain;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.joml.Vector3i;

final class Foreman {
    enum Kind { DIG, LAY, RAISE, LACK, DONE }

    record Job(Kind kind, Vector3i cell, Piece piece, Step stand) {}

    private static final Job DONE = new Job(Kind.DONE, null, null, null);
    private static final Job LACK = new Job(Kind.LACK, null, null, null);
    private static final int YARD = 6;
    private static final int FENCE = 10;
    private static final int MAX_PILLAR = 14;
    private static final int MAX_FAILURES = 3;

    private final Terrain terrain;
    private final Grounds site;
    private final Backlog backlog;
    private final Blueprint.Box box;
    private final Set<Vector3i> props;
    private final Stance stance;
    private final PathFinder paths;
    private final Map<Vector3i, Integer> failures = new HashMap<>();
    private Step summit;
    private Vector3i last;
    private boolean inside;

    Foreman(Terrain terrain, Grounds site, Blueprint plan, Set<Vector3i> props, boolean repairing) {
        this.terrain = terrain;
        this.site = site;
        this.props = props;
        box = plan.box();
        stance = new Stance(terrain, site, box, props);
        paths = new PathFinder(this::fenced);
        backlog = new Backlog(terrain, site, plan, props, repairing);
    }

    void omit(String item) {
        backlog.omitted.add(item);
    }

    boolean flawed() {
        return !backlog.stranded.isEmpty() || !backlog.omitted.isEmpty();
    }

    void fail(Job job) {
        summit = null;
        if (failures.merge(job.cell, 1, Integer::sum) >= MAX_FAILURES) {
            backlog.stranded.add(job.cell);
        }
    }

    Set<Vector3i> stranded() {
        return backlog.stranded;
    }

    List<Piece> remaining() {
        return backlog.remaining();
    }

    Job next(Step me) {
        stance.renew();
        if (summit != null && me.x() == summit.x() && me.z() == summit.z() && me.y() < summit.y()) {
            return site.bricks() > 0 ? raise(me) : LACK;
        }
        summit = null;
        TreeMap<Integer, List<Job>> pending = backlog.pending();
        boolean perched = props.contains(stance.below(me));
        if (perched) {
            for (Map.Entry<Integer, List<Job>> rank : pending.entrySet()) {
                Job job = rank.getKey() == Backlog.CLEANING ? null : choose(rank.getValue(), List.of(me));
                if (job != null) {
                    return job;
                }
            }
        }
        List<Step> reachable = pending.isEmpty() ? List.of() : reachable(me);
        for (Map.Entry<Integer, List<Job>> rank : pending.entrySet()) {
            Job job = choose(rank.getValue(), reachable);
            if (job != null) {
                return job;
            }
            if (rank.getValue().stream().anyMatch(this::unsupplied)) {
                return LACK;
            }
            if (perched && terrain.at(me.x(), me.y() - 2, me.z()).solid()) {
                return new Job(Kind.DIG, stance.below(me), null, me);
            }
            job = perch(rank.getValue(), reachable);
            if (job != null) {
                return job;
            }
            if (rank.getKey() != Backlog.CLEANING && pending.containsKey(Backlog.CLEANING)) {
                job = choose(pending.get(Backlog.CLEANING), reachable);
                if (job != null) {
                    return job;
                }
            }
            rank.getValue().forEach(left -> backlog.stranded.add(left.cell));
        }
        return DONE;
    }

    private boolean unsupplied(Job job) {
        return job.kind == Kind.LAY && !site.supplied(job.piece.item());
    }

    private Job choose(List<Job> wanted, List<Step> stands) {
        wanted.sort(Comparator.comparingDouble(job -> last == null ? -job.cell.y : last.distanceSquared(job.cell)));
        Job footing = null;
        for (Step stand : stands) {
            for (Job job : wanted) {
                if (!stance.able(stand, stand, job)) {
                    continue;
                }
                Job chosen = new Job(job.kind, job.cell, job.piece, stand);
                if (job.kind != Kind.DIG || !job.cell.equals(stance.below(stand))) {
                    last = job.cell;
                    return chosen;
                }
                footing = footing == null ? chosen : footing;
            }
        }
        return footing;
    }

    private Job perch(List<Job> wanted, List<Step> stands) {
        for (int height = 1; height <= MAX_PILLAR; height++) {
            for (Step base : stands) {
                Step top = new Step(base.x(), base.y() + height, base.z());
                if (!pillar(base, height)) {
                    continue;
                }
                for (Job job : wanted) {
                    if (stance.able(top, base, job)) {
                        if (site.bricks() < height) {
                            return LACK;
                        }
                        summit = top;
                        return raise(base);
                    }
                }
            }
        }
        return null;
    }

    private boolean pillar(Step base, int height) {
        if (!terrain.at(base.x(), base.y() - 1, base.z()).solid()) {
            return false;
        }
        for (int rise = 0; rise < height + 2; rise++) {
            Vector3i cell = new Vector3i(base.x(), base.y() + rise, base.z());
            if (terrain.at(cell.x, cell.y, cell.z) != Terrain.Cell.OPEN || rise < height && backlog.occupied.contains(cell)) {
                return false;
            }
        }
        return true;
    }

    private static Job raise(Step feet) {
        return new Job(Kind.RAISE, new Vector3i(feet.x(), feet.y(), feet.z()), null, feet);
    }

    List<Step> way(Step me, Step stand) {
        paths.renew();
        inside = box.over(me.x(), me.z(), FENCE);
        return paths.nearest(me.x(), me.y(), me.z(), stand::equals);
    }

    private Terrain.Cell fenced(int x, int y, int z) {
        return !inside || box.over(x, z, FENCE) ? terrain.at(x, y, z) : Terrain.Cell.SOLID;
    }

    private List<Step> reachable(Step me) {
        List<Step> found = new ArrayList<>();
        paths.renew();
        inside = box.over(me.x(), me.z(), FENCE);
        paths.nearest(me.x(), me.y(), me.z(), step -> {
            if (box.over(step.x(), step.z(), YARD) && terrain.at(step.x(), step.y(), step.z()) == Terrain.Cell.OPEN) {
                found.add(step);
            }
            return false;
        });
        return found;
    }
}
