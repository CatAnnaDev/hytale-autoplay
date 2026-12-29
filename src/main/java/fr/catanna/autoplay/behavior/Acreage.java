package fr.catanna.autoplay.behavior;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import org.joml.Vector3dc;
import org.joml.Vector3i;

final class Acreage {
    enum Growth { EMPTY, WEED, GROWING, RIPE, BLOCKED }

    enum Chore { NONE, CLEAR, TILL, SOW, REAP }

    static final int SIZE = 9;

    private static final int NEAREST = 4;
    private static final int FARTHEST = 12;
    private static final int HEIGHT = 3;

    private Acreage() {}

    static List<Vector3i> plots(Vector3i center) {
        List<Vector3i> plots = new ArrayList<>(SIZE);
        for (int index = 0; index < SIZE; index++) {
            plots.add(new Vector3i(center.x + index / 3 - 1, center.y, center.z + index % 3 - 1));
        }
        return plots;
    }

    static List<Vector3i> plots(List<Vector3i> centers, Vector3dc from, double range) {
        List<Vector3i> plots = new ArrayList<>();
        for (Vector3i center : centers) {
            if (from.distance(center.x, center.y, center.z) <= range) {
                plots.addAll(plots(center));
            }
        }
        plots.sort((left, right) -> Double.compare(from.distanceSquared(left.x + 0.5, left.y, left.z + 0.5),
            from.distanceSquared(right.x + 0.5, right.y, right.z + 0.5)));
        return plots;
    }

    static Vector3i site(Vector3i base, Predicate<Vector3i> fertile) {
        for (int radius = NEAREST; radius <= FARTHEST; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                int step = Math.abs(dx) == radius ? 1 : 2 * radius;
                for (int dz = -radius; dz <= radius; dz += step) {
                    for (int dy = -HEIGHT; dy <= HEIGHT; dy++) {
                        Vector3i center = new Vector3i(base.x + dx, base.y + dy, base.z + dz);
                        if (fertile.test(center) && plots(center).stream().allMatch(fertile)) {
                            return center;
                        }
                    }
                }
            }
        }
        return null;
    }

    static Chore judge(boolean tilled, boolean arable, Growth above, int seeds, int beds) {
        return switch (above) {
            case RIPE -> Chore.REAP;
            case GROWING, BLOCKED -> Chore.NONE;
            case WEED -> (tilled || arable) && seeds > beds ? Chore.CLEAR : Chore.NONE;
            case EMPTY -> tilled ? seeds > 0 ? Chore.SOW : Chore.NONE
                : arable && seeds > beds ? Chore.TILL : Chore.NONE;
        };
    }

    static int seeds(int carried, int essence, int price) {
        return carried + essence / price;
    }
}
