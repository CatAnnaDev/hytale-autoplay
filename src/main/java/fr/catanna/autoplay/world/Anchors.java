package fr.catanna.autoplay.world;

import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3i;

public final class Anchors {
    private Anchors() {}

    public static List<Integer> replaced(List<Vector3i> points, Vector3i place, double radius, int most) {
        List<Integer> replaced = new ArrayList<>();
        List<Integer> kept = new ArrayList<>();
        for (int index = 0; index < points.size(); index++) {
            (points.get(index).distance(place) < radius ? replaced : kept).add(index);
        }
        if (kept.size() >= most) {
            kept.sort((one, other) -> Long.compare(
                points.get(other).distanceSquared(place), points.get(one).distanceSquared(place)));
            replaced.addAll(kept.subList(0, kept.size() - most + 1));
        }
        return replaced;
    }
}
