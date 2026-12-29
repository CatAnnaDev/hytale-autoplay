package fr.catanna.autoplay.items;

import fr.catanna.autoplay.world.Blueprint;
import fr.catanna.autoplay.world.Blueprint.Piece;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.joml.Vector3i;

final class Canvas {
    enum Facing {
        SOUTH, EAST, NORTH, WEST;

        private Facing mirrored() {
            return this == EAST ? WEST : this == WEST ? EAST : this;
        }

        private boolean lengthwise() {
            return this == SOUTH || this == NORTH;
        }
    }

    private final int axis;
    private final boolean mirrored;
    private final Map<Vector3i, Piece> pieces = new LinkedHashMap<>();
    private final Set<Vector3i> taken = new HashSet<>();
    private final Set<Vector3i> hollow = new HashSet<>();
    private final List<Vector3i> berth = new ArrayList<>();

    Canvas(int axis, boolean mirrored) {
        this.axis = axis;
        this.mirrored = mirrored;
    }

    void trace(Blueprint core) {
        core.pieces().forEach(this::put);
        core.hollow().forEach(this::clear);
        berth.addAll(core.berth());
    }

    void cube(String item, int x, int y, int z) {
        lay(item, Facing.SOUTH, x, y, z);
    }

    void fill(String item, int left, int right, int bottom, int top, int back, int front) {
        for (int y = bottom; y <= top; y++) {
            for (int z = back; z <= front; z++) {
                for (int x = left; x <= right; x++) {
                    cube(item, x, y, z);
                }
            }
        }
    }

    void air(int left, int right, int bottom, int top, int back, int front) {
        for (int y = bottom; y <= top; y++) {
            for (int z = back; z <= front; z++) {
                for (int x = left; x <= right; x++) {
                    clear(cell(x, y, z));
                }
            }
        }
    }

    void lay(String item, Facing facing, int x, int y, int z) {
        if (item != null) {
            put(new Piece(cell(x, y, z), item, turn(facing), List.of()));
        }
    }

    void bench(String item, Facing facing, int x, int y, int z, boolean tall) {
        Facing front = mirrored ? facing.mirrored() : facing;
        int farX = front.lengthwise() ? x + 1 : x;
        int farZ = front.lengthwise() ? z : z + 1;
        Vector3i low = cell(mirrored ? farX : x, y, z);
        Vector3i high = cell(mirrored ? x : farX, y, farZ);
        boolean first = front == Facing.NORTH || front == Facing.EAST;
        Vector3i origin = first ? low : high;
        Vector3i beside = first ? high : low;
        List<Vector3i> covers = new ArrayList<>(List.of(beside));
        if (tall) {
            covers.add(new Vector3i(origin.x, y + 1, origin.z));
            covers.add(new Vector3i(beside.x, y + 1, beside.z));
        }
        put(new Piece(origin, item, front.ordinal(), covers));
    }

    Blueprint finish(String name) {
        return new Blueprint(name, List.copyOf(pieces.values()), Set.copyOf(hollow), List.copyOf(berth));
    }

    private void put(Piece piece) {
        if (!taken.contains(piece.cell()) && piece.covers().stream().noneMatch(taken::contains)) {
            pieces.put(piece.cell(), piece);
            taken.add(piece.cell());
            taken.addAll(piece.covers());
        }
    }

    private void clear(Vector3i cell) {
        if (taken.add(cell)) {
            hollow.add(cell);
        }
    }

    private int turn(Facing facing) {
        return (mirrored ? facing.mirrored() : facing).ordinal();
    }

    private Vector3i cell(int x, int y, int z) {
        return new Vector3i(mirrored ? axis - x : x, y, z);
    }
}
