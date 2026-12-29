package fr.catanna.autoplay.behavior;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import org.joml.Vector3i;

final class Lode {
    static final int LARGEST = 48;

    private final Set<Vector3i> left = new HashSet<>();

    void trace(Vector3i start, Predicate<Vector3i> same) {
        left.clear();
        Deque<Vector3i> open = new ArrayDeque<>(List.of(new Vector3i(start)));
        Set<Vector3i> known = new HashSet<>(open);
        while (!open.isEmpty() && left.size() < LARGEST) {
            Vector3i block = open.poll();
            for (int side = 0; side < 27; side++) {
                Vector3i next = new Vector3i(block.x + side % 3 - 1, block.y + side / 3 % 3 - 1, block.z + side / 9 - 1);
                if (known.add(next) && same.test(next)) {
                    left.add(next);
                    open.add(next);
                }
            }
        }
    }

    void descend(Vector3i top, Predicate<Vector3i> same) {
        left.clear();
        for (Vector3i block = new Vector3i(top).sub(0, 1, 0); left.size() < LARGEST && same.test(block);
             block = new Vector3i(block).sub(0, 1, 0)) {
            left.add(block);
        }
    }

    List<Vector3i> around(Vector3i place) {
        List<Vector3i> sorted = new ArrayList<>(left);
        sorted.sort(Comparator.comparingDouble(block -> block.distanceSquared(place)));
        return sorted;
    }

    Vector3i next(Vector3i place, Predicate<Vector3i> suitable) {
        for (Vector3i block : around(place)) {
            if (suitable.test(block)) {
                left.remove(block);
                return block;
            }
        }
        return null;
    }

    void hold(List<Vector3i> blocks) {
        left.clear();
        left.addAll(blocks);
    }

    List<Vector3i> with(Vector3i current) {
        List<Vector3i> all = new ArrayList<>(left);
        all.add(current);
        return all;
    }

    void take(Vector3i block) {
        left.remove(block);
    }

    void clear() {
        left.clear();
    }
}
