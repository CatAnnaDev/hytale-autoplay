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
import org.joml.Vector3i;

public record Remodel(Blueprint house, Map<Vector3i, String> relics) {
    private static final String ANCHOR = "Bench_WorkBench";

    public record Frame(PrefabRotation turn, Vector3i shift, boolean mirrored) {
        public Blueprint place(Timber timber, int level) {
            return Manor.design(timber, level, mirrored).placed(turn, shift);
        }

        public Frame flipped() {
            return new Frame(turn, shift, !mirrored);
        }
    }

    public static Frame survey(Blueprint house, Timber timber) {
        Map<Vector3i, Piece> built = index(house);
        for (boolean mirrored : new boolean[] {false, true}) {
            Blueprint design = Manor.design(timber, Manor.level(house.name()), mirrored);
            for (PrefabRotation turn : PrefabRotation.VALUES) {
                Blueprint turned = design.placed(turn, new Vector3i());
                Piece anchor = anchors(turned).getFirst();
                for (Piece candidate : anchors(house)) {
                    Vector3i shift = new Vector3i(candidate.cell()).sub(anchor.cell());
                    if (turned.pieces().stream().filter(Remodel::fixed).allMatch(piece ->
                        same(piece, built.get(new Vector3i(piece.cell()).add(shift))))) {
                        return new Frame(turn, shift, mirrored);
                    }
                }
            }
        }
        return null;
    }

    public static Remodel merge(Blueprint old, Blueprint next) {
        Map<Vector3i, Piece> built = index(old);
        Map<Vector3i, Piece> planned = new HashMap<>();
        List<Piece> pieces = new ArrayList<>(next.pieces().size());
        for (Piece piece : next.pieces()) {
            Piece before = built.get(piece.cell());
            boolean kept = before != null
                && (piece.cube() && (before.cube() || before.opening() && !before.door())
                || before.opening() && piece.opening() && before.door() == piece.door());
            Piece chosen = before != null && before.item().equals(piece.item()) ? before
                : kept ? piece.of(before.item()) : piece;
            pieces.add(chosen);
            planned.put(chosen.cell(), chosen);
        }
        Map<Vector3i, String> relics = new HashMap<>();
        Set<Vector3i> hollow = new HashSet<>(next.hollow());
        Map<Long, Integer> tops = new HashMap<>();
        next.pieces().forEach(piece -> tops.merge(column(piece.cell()), piece.cell().y, Math::max));
        for (Piece before : old.pieces()) {
            Piece after = planned.get(before.cell());
            if (before.loose() || after != null && after.item().equals(before.item())) {
                continue;
            }
            if (fixed(before)) {
                return null;
            }
            if (after == null && before.cube() && !hollow.contains(before.cell())
                && tops.getOrDefault(column(before.cell()), Integer.MIN_VALUE) > before.cell().y) {
                pieces.add(before);
                continue;
            }
            relics.put(before.cell(), before.item());
            if (after == null) {
                hollow.add(before.cell());
            }
        }
        return new Remodel(new Blueprint(next.name(), List.copyOf(pieces), hollow, next.berth()), relics);
    }

    private static long column(Vector3i cell) {
        return (long) cell.x << 32 | cell.z & 0xFFFFFFFFL;
    }

    private static boolean fixed(Piece piece) {
        return piece.fitting() && !piece.opening() && !piece.item().equals(Timber.TORCH);
    }

    private static boolean same(Piece piece, Piece other) {
        return other != null && other.item().equals(piece.item()) && other.rotation() == piece.rotation();
    }

    private static List<Piece> anchors(Blueprint house) {
        return house.pieces().stream().filter(piece -> piece.item().equals(ANCHOR)).toList();
    }

    private static Map<Vector3i, Piece> index(Blueprint house) {
        Map<Vector3i, Piece> index = HashMap.newHashMap(house.pieces().size());
        house.pieces().forEach(piece -> index.put(piece.cell(), piece));
        return index;
    }
}
