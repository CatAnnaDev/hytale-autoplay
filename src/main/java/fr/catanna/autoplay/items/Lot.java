package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.prefab.PrefabRotation;
import fr.catanna.autoplay.world.Blueprint;
import fr.catanna.autoplay.world.Blueprint.Piece;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import org.joml.Vector3i;

public record Lot(Blueprint house, double cost) {
    public enum Kind { OPEN, GROUND, GROWTH, BUILT, FLUID }

    public interface Land {
        Kind at(int x, int y, int z);
    }

    private static final int RADIUS = 24;
    private static final int CLIMB = 12;
    private static final int MAX_STEP = 3;
    private static final int MARGIN = 1;
    private static final int MAX_FOUNDATION = 5;
    private static final int HEADROOM = 3;
    private static final double MAX_EARTHWORK = 1.5;
    private static final double GROWTH_COST = 4;
    private static final double PORCH_COST = 4;
    private static final double DISTANCE_COST = 0.7;
    private static final int MAX_CUTTING = 400;
    private static final int MAX_FILLING = 260;
    private static final int INVALID = Integer.MIN_VALUE;

    public record Extension(Blueprint house, List<Vector3i> obstacles) {}

    private record Column(int height, int growth) {}

    private record Spot(int x, int y, int z, double cost) {}

    public static Lot find(Land land, Blueprint plan, Vector3i center) {
        return find(land, plan, plan, center);
    }

    public static Lot find(Land land, Blueprint plan, Blueprint start, Vector3i center) {
        int width = 2 * RADIUS + 1;
        Column[][] columns = new Column[width][width];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                columns[x][z] = survey(land, center.x - RADIUS + x, center.y, center.z - RADIUS + z);
            }
        }
        Spot best = null;
        PrefabRotation facing = null;
        for (PrefabRotation turn : PrefabRotation.VALUES) {
            Blueprint turned = plan.turned(turn);
            Vector3i size = turned.box().max();
            List<int[]> porches = porches(turned);
            for (int x = MARGIN; x + size.x + MARGIN < width; x++) {
                for (int z = MARGIN; z + size.z + MARGIN < width; z++) {
                    Spot spot = appraise(columns, x, z, size, porches, best == null ? Double.POSITIVE_INFINITY : best.cost);
                    if (spot != null) {
                        best = spot;
                        facing = turn;
                    }
                }
            }
        }
        if (best == null) {
            return null;
        }
        Vector3i corner = plan.placed(facing, new Vector3i()).box().min();
        Vector3i origin =
            new Vector3i(center.x - RADIUS + best.x - corner.x, best.y - 1, center.z - RADIUS + best.z - corner.z);
        return new Lot(founded(land, start.placed(facing, origin),
            porches(start.placed(facing, new Vector3i())), origin), best.cost);
    }

    private static Column survey(Land land, int x, int center, int z) {
        int growth = 0;
        for (int y = center + CLIMB; y >= center - CLIMB; y--) {
            switch (land.at(x, y, z)) {
                case GROUND -> {
                    return new Column(y == center + CLIMB ? INVALID : y + 1, growth);
                }
                case GROWTH -> growth++;
                case BUILT, FLUID -> {
                    return new Column(INVALID, 0);
                }
                case OPEN -> {}
            }
        }
        return new Column(INVALID, 0);
    }

    private static Spot appraise(Column[][] columns, int left, int top, Vector3i size, List<int[]> porches, double limit) {
        int half = columns.length / 2;
        double cost = DISTANCE_COST * Math.hypot(left + size.x / 2.0 - half, top + size.z / 2.0 - half);
        int total = 0;
        int lowest = Integer.MAX_VALUE;
        int highest = INVALID;
        for (int x = left - MARGIN; x <= left + size.x + MARGIN; x++) {
            for (int z = top - MARGIN; z <= top + size.z + MARGIN; z++) {
                Column column = columns[x][z];
                if (column.height == INVALID) {
                    return null;
                }
                cost += column.growth * GROWTH_COST;
                lowest = Math.min(lowest, column.height);
                highest = Math.max(highest, column.height);
                total += column.height;
            }
            if (cost >= limit || highest - lowest > 2 * MAX_STEP) {
                return null;
            }
        }
        int area = (size.x + 1 + 2 * MARGIN) * (size.z + 1 + 2 * MARGIN);
        int level = Math.round((float) total / area);
        if (highest - level > MAX_STEP || level - lowest > MAX_STEP) {
            return null;
        }
        int earthwork = 0;
        for (int x = left; x <= left + size.x; x++) {
            for (int z = top; z <= top + size.z; z++) {
                earthwork += Math.abs(columns[x][z].height - level);
            }
        }
        for (int[] porch : porches) {
            int step = Math.abs(columns[left + porch[0]][top + porch[1]].height - level);
            if (step > 1) {
                return null;
            }
            cost += PORCH_COST * step;
        }
        cost += earthwork;
        return earthwork > MAX_EARTHWORK * area || cost >= limit ? null : new Spot(left, level, top, cost);
    }

    private static List<int[]> porches(Blueprint plan) {
        Set<Vector3i> occupied = plan.occupied();
        List<int[]> porches = new ArrayList<>();
        for (Piece piece : plan.pieces()) {
            for (int side = 0; piece.door() && piece.cell().y == 1 && side < 4; side++) {
                Vector3i cell = new Vector3i(piece.cell());
                do {
                    cell.add(side == 0 ? 1 : side == 1 ? -1 : 0, 0, side == 2 ? 1 : side == 3 ? -1 : 0);
                } while (plan.hollow().contains(cell));
                if (!occupied.contains(cell)) {
                    porches.add(new int[] {cell.x, cell.z});
                }
            }
        }
        return porches;
    }

    private static Blueprint founded(Land land, Blueprint house, List<int[]> porches, Vector3i origin) {
        Map<Long, Vector3i> bottoms = new HashMap<>();
        for (Piece piece : house.pieces()) {
            if (piece.cell().y <= origin.y) {
                bottoms.merge((long) piece.cell().x << 32 | piece.cell().z & 0xFFFFFFFFL, piece.cell(),
                    (one, other) -> one.y <= other.y ? one : other);
            }
        }
        List<Piece> pieces = new ArrayList<>();
        Set<Vector3i> hollow = new HashSet<>(house.hollow());
        for (int[] porch : porches) {
            for (int height = 1; height <= HEADROOM; height++) {
                hollow.add(new Vector3i(origin.x + porch[0], origin.y + height, origin.z + porch[1]));
            }
        }
        for (Vector3i cell : bottoms.values()) {
            for (int depth = 1; depth <= MAX_FOUNDATION; depth++) {
                Kind kind = land.at(cell.x, cell.y - depth, cell.z);
                if (kind != Kind.OPEN && kind != Kind.GROWTH) {
                    break;
                }
                pieces.add(new Piece(new Vector3i(cell.x, cell.y - depth, cell.z), Blueprint.ANY, 0, List.of()));
            }
        }
        pieces.addAll(house.pieces());
        return new Blueprint(house.name(), List.copyOf(pieces), hollow, house.berth());
    }

    public static Extension extend(Land land, Blueprint local, PrefabRotation turn, Vector3i shift, Blueprint merged,
                                   Predicate<Vector3i> own) {
        List<Vector3i> obstacles = new ArrayList<>();
        int earthwork = 0;
        Set<Vector3i> cells = merged.occupied();
        cells.addAll(merged.hollow());
        for (Vector3i cell : cells) {
            if (own.test(cell)) {
                continue;
            }
            switch (land.at(cell.x, cell.y, cell.z)) {
                case FLUID -> {
                    return null;
                }
                case BUILT -> obstacles.add(cell);
                case GROUND -> earthwork += cell.y > shift.y ? 1 : 0;
                case GROWTH, OPEN -> {}
            }
        }
        Blueprint turned = local.placed(turn, new Vector3i());
        Blueprint house = founded(land, merged, porches(turned), shift);
        int filling = house.pieces().size() - merged.pieces().size();
        return earthwork > MAX_CUTTING || filling > MAX_FILLING ? null : new Extension(house, obstacles);
    }
}
