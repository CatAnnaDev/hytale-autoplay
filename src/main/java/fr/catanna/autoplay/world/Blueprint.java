package fr.catanna.autoplay.world;

import com.hypixel.hytale.server.core.prefab.PrefabRotation;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.joml.Vector3i;

public record Blueprint(String name, List<Piece> pieces, Set<Vector3i> hollow, List<Vector3i> berth) {
    public static final String ANY = "*";
    private static final String DOOR = "_Door";
    private static final String WINDOW = "_Window";
    private static final String STATE = "_State_Definitions_";
    private static final List<String> FITTINGS = List.of("Furniture_", "Bench_", "Deco_", "Container_");

    private static final List<String> SHAPED = List.of("_Roof", "_Stairs", "_Half", "_Beam", "_Fence", "_Wall");

    public record Piece(Vector3i cell, String item, int rotation, List<Vector3i> covers) {
        public boolean loose() {
            return item.equals(ANY);
        }

        public boolean door() {
            return item.endsWith(DOOR);
        }

        public boolean fitting() {
            return FITTINGS.stream().anyMatch(item::startsWith);
        }

        public boolean opening() {
            return door() || item.endsWith(WINDOW);
        }

        public boolean cube() {
            return !loose() && !fitting() && SHAPED.stream().noneMatch(item::contains);
        }

        public Piece of(String other) {
            return new Piece(cell, other, rotation, covers);
        }

        private Piece map(PrefabRotation turn, Vector3i shift) {
            return new Piece(place(cell, turn, shift), item, turn.getRotation(rotation),
                covers.stream().map(cover -> place(cover, turn, shift)).toList());
        }
    }

    public record Box(Vector3i min, Vector3i max) {
        public boolean contains(int x, int y, int z, int margin) {
            return y >= min.y - margin && y <= max.y + margin && over(x, z, margin);
        }

        public boolean over(int x, int z, int margin) {
            return x >= min.x - margin && x <= max.x + margin && z >= min.z - margin && z <= max.z + margin;
        }
    }

    public static String base(String block) {
        int state = block.indexOf(STATE);
        return state < 0 ? block : block.substring(block.startsWith("*") ? 1 : 0, state);
    }

    public Blueprint placed(PrefabRotation turn, Vector3i shift) {
        Set<Vector3i> cleared = HashSet.newHashSet(hollow.size());
        hollow.forEach(cell -> cleared.add(place(cell, turn, shift)));
        return new Blueprint(name, pieces.stream().map(piece -> piece.map(turn, shift)).toList(), cleared,
            berth.stream().map(cell -> place(cell, turn, shift)).toList());
    }

    public Blueprint turned(PrefabRotation turn) {
        Blueprint turned = placed(turn, new Vector3i());
        Vector3i corner = turned.box().min();
        return turned.placed(PrefabRotation.ROTATION_0, new Vector3i(-corner.x, 0, -corner.z));
    }

    public Box box() {
        Vector3i min = new Vector3i(Integer.MAX_VALUE);
        Vector3i max = new Vector3i(Integer.MIN_VALUE);
        for (Piece piece : pieces) {
            min.min(piece.cell);
            max.max(piece.cell);
            for (Vector3i cover : piece.covers) {
                min.min(cover);
                max.max(cover);
            }
        }
        for (Vector3i cell : hollow) {
            min.min(cell);
            max.max(cell);
        }
        return new Box(min, max);
    }

    public Set<Vector3i> occupied() {
        Set<Vector3i> occupied = HashSet.newHashSet(pieces.size() * 2);
        for (Piece piece : pieces) {
            occupied.add(piece.cell);
            occupied.addAll(piece.covers);
        }
        return occupied;
    }

    public Map<String, Integer> bill() {
        Map<String, Integer> bill = new LinkedHashMap<>();
        for (Piece piece : pieces) {
            if (!piece.loose()) {
                bill.merge(piece.item, 1, Integer::sum);
            }
        }
        return bill;
    }

    private static Vector3i place(Vector3i cell, PrefabRotation turn, Vector3i shift) {
        Vector3i moved = new Vector3i(cell);
        turn.rotate(moved);
        return moved.add(shift);
    }
}
