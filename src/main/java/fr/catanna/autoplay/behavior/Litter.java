package fr.catanna.autoplay.behavior;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Predicate;
import org.joml.Vector3d;
import org.joml.Vector3dc;

final class Litter {
    private static final long MEMORY_NANOS = 600_000_000_000L;
    private static final double SPREAD = 9;

    private record Heap(String item, Vector3d place, long at) {}

    private final Deque<Heap> heaps = new ArrayDeque<>();

    void add(String item, Vector3dc place) {
        heaps.add(new Heap(item, new Vector3d(place), System.nanoTime()));
    }

    void forgive(Predicate<String> wanted) {
        heaps.removeIf(heap -> wanted.test(heap.item()));
    }

    boolean contains(String item, Vector3dc place) {
        while (!heaps.isEmpty() && System.nanoTime() - heaps.peek().at() > MEMORY_NANOS) {
            heaps.poll();
        }
        for (Heap heap : heaps) {
            if (heap.item().equals(item) && heap.place().distance(place) <= SPREAD) {
                return true;
            }
        }
        return false;
    }
}
