package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.behavior.Foreman.Job;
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

final class Backlog {
    static final int CLEANING = 3000;

    private static final int CLEARING = -1;
    private static final int RAZING = 900;
    private static final int FITTING = 1000;
    private static final int DOOR = 2000;

    final Set<Vector3i> occupied = new HashSet<>();
    final Set<Vector3i> stranded = new HashSet<>();
    final Set<String> omitted = new HashSet<>();

    private final Terrain terrain;
    private final Grounds site;
    private final Blueprint plan;
    private final Blueprint.Box box;
    private final Set<Vector3i> props;
    private final boolean repairing;
    private final Map<Long, Integer> tops = new HashMap<>();

    Backlog(Terrain terrain, Grounds site, Blueprint plan, Set<Vector3i> props, boolean repairing) {
        this.terrain = terrain;
        this.site = site;
        this.plan = plan;
        this.props = props;
        this.repairing = repairing;
        box = plan.box();
        for (Piece piece : plan.pieces()) {
            occupied.add(piece.cell());
            occupied.addAll(piece.covers());
            tops.merge(column(piece.cell()), piece.cell().y, Math::max);
        }
    }

    List<Piece> remaining() {
        return plan.pieces().stream().filter(piece -> !settled(piece))
            .sorted(Comparator.comparingInt(this::rank)).toList();
    }

    private static long column(Vector3i cell) {
        return (long) cell.x << 32 | cell.z & 0xFFFFFFFFL;
    }

    private boolean roofed(Vector3i cell) {
        return tops.getOrDefault(column(cell), Integer.MIN_VALUE) > cell.y;
    }

    TreeMap<Integer, List<Job>> pending() {
        TreeMap<Integer, List<Job>> pending = new TreeMap<>();
        Set<Vector3i> clearing = new HashSet<>();
        for (Piece piece : plan.pieces()) {
            if (settled(piece)) {
                continue;
            }
            boolean blocked = obstructs(piece.cell(), clearing);
            for (Vector3i cover : piece.covers()) {
                blocked |= obstructs(cover, clearing);
            }
            if (!blocked && !stranded.contains(piece.cell())) {
                pending.computeIfAbsent(rank(piece), key -> new ArrayList<>())
                    .add(new Job(Foreman.Kind.LAY, piece.cell(), piece, null));
            }
        }
        Set<Vector3i> razing = new HashSet<>();
        if (!repairing) {
            plan.hollow().forEach(cell -> obstructs(cell, site.relic(cell) && roofed(cell) ? razing : clearing));
        }
        dig(pending, CLEARING, clearing);
        dig(pending, RAZING, razing);
        Set<Vector3i> cleaning = new HashSet<>();
        for (Vector3i prop : props) {
            if (!occupied.contains(prop) && terrain.at(prop.x, prop.y, prop.z).solid()) {
                cleaning.add(prop);
            }
        }
        dig(pending, CLEANING, cleaning);
        return pending;
    }

    private void dig(TreeMap<Integer, List<Job>> pending, int rank, Set<Vector3i> cells) {
        cells.removeAll(stranded);
        List<Job> jobs = new ArrayList<>(cells.size());
        for (Vector3i cell : cells) {
            if (!cells.contains(new Vector3i(cell.x, cell.y + 1, cell.z)) && !site.bears(cell)) {
                jobs.add(new Job(Foreman.Kind.DIG, cell, null, null));
            }
        }
        if (!jobs.isEmpty()) {
            pending.put(rank, jobs);
        }
    }

    private boolean obstructs(Vector3i cell, Set<Vector3i> clearing) {
        boolean prop = props.contains(cell);
        Grounds.Ground ground = site.at(cell);
        if (ground == Grounds.Ground.LOOSE && (!prop || occupied.contains(cell))) {
            clearing.add(cell);
        }
        return ground != Grounds.Ground.FREE;
    }

    private boolean settled(Piece piece) {
        return omitted.contains(piece.item()) || site.matches(piece) || !piece.fitting() && sealed(piece.cell());
    }

    private boolean sealed(Vector3i cell) {
        return site.at(cell) == Grounds.Ground.FREE
            && terrain.at(cell.x, cell.y + 1, cell.z).solid() && terrain.at(cell.x, cell.y - 1, cell.z).solid()
            && terrain.at(cell.x + 1, cell.y, cell.z).solid() && terrain.at(cell.x - 1, cell.y, cell.z).solid()
            && terrain.at(cell.x, cell.y, cell.z + 1).solid() && terrain.at(cell.x, cell.y, cell.z - 1).solid();
    }

    private int rank(Piece piece) {
        return piece.loose() && piece.cell().y <= box.min().y ? 0
            : piece.door() ? DOOR : piece.fitting() ? FITTING + piece.cell().y - box.min().y
            : 1 + piece.cell().y - box.min().y;
    }
}
