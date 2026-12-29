package fr.catanna.autoplay.world;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.joml.Vector3i;

public final class Contour {
    public record Edge(Vector3i from, Vector3i to) {}

    private static final int[][] AXES = {{1, 0, 0}, {0, 1, 0}, {0, 0, 1}};

    private Contour() {}

    public static List<Edge> of(Collection<Vector3i> cells) {
        Set<Vector3i> filled = new HashSet<>(cells);
        List<Edge> edges = new ArrayList<>();
        for (int axis = 0; axis < AXES.length; axis++) {
            trace(filled, axis, edges);
        }
        return edges;
    }

    private static void trace(Set<Vector3i> filled, int axis, List<Edge> edges) {
        int[] along = AXES[axis];
        int[] side = AXES[(axis + 1) % 3];
        int[] other = AXES[(axis + 2) % 3];
        Set<Vector3i> sharp = new HashSet<>();
        for (Vector3i cell : filled) {
            for (int corner = 0; corner < 4; corner++) {
                Vector3i start = shifted(shifted(cell, side, corner & 1), other, corner >> 1);
                if (!sharp.contains(start) && sharp(filled, start, side, other)) {
                    sharp.add(start);
                }
            }
        }
        List<Vector3i> starts = new ArrayList<>(sharp);
        starts.removeIf(start -> sharp.contains(shifted(start, along, -1)));
        starts.sort(Comparator.comparingInt((Vector3i start) -> start.x).thenComparingInt(start -> start.y)
            .thenComparingInt(start -> start.z));
        for (Vector3i start : starts) {
            Vector3i end = start;
            while (sharp.contains(end)) {
                end = shifted(end, along, 1);
            }
            edges.add(new Edge(start, end));
        }
    }

    private static boolean sharp(Set<Vector3i> filled, Vector3i start, int[] side, int[] other) {
        boolean here = filled.contains(start);
        boolean across = filled.contains(shifted(start, side, -1));
        boolean behind = filled.contains(shifted(start, other, -1));
        boolean opposite = filled.contains(shifted(shifted(start, side, -1), other, -1));
        return !(here == across && behind == opposite || here == behind && across == opposite);
    }

    private static Vector3i shifted(Vector3i cell, int[] axis, int by) {
        return new Vector3i(cell.x + axis[0] * by, cell.y + axis[1] * by, cell.z + axis[2] * by);
    }
}
