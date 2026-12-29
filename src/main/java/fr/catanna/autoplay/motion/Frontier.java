package fr.catanna.autoplay.motion;

import java.util.Arrays;

final class Frontier {
    private static final int ABSENT = -1;

    private int[] heap = new int[1024];
    private int[] places = new int[1024];
    private double[] ranks = new double[1024];
    private int size;

    Frontier() {
        Arrays.fill(places, ABSENT);
    }

    boolean isEmpty() {
        return size == 0;
    }

    void clear() {
        Arrays.fill(places, ABSENT);
        size = 0;
    }

    void offer(int node, double rank) {
        if (node >= places.length) {
            int before = places.length;
            places = Arrays.copyOf(places, Math.max(node + 1, before * 2));
            ranks = Arrays.copyOf(ranks, places.length);
            Arrays.fill(places, before, places.length, ABSENT);
        }
        ranks[node] = rank;
        if (places[node] == ABSENT) {
            if (size == heap.length) {
                heap = Arrays.copyOf(heap, size * 2);
            }
            places[node] = size;
            heap[size++] = node;
        }
        rise(places[node]);
    }

    int poll() {
        int first = heap[0];
        places[first] = ABSENT;
        int last = heap[--size];
        if (size > 0) {
            heap[0] = last;
            places[last] = 0;
            sink();
        }
        return first;
    }

    private void rise(int from) {
        int node = heap[from];
        int place = from;
        while (place > 0) {
            int above = (place - 1) >> 1;
            if (ranks[heap[above]] <= ranks[node]) {
                break;
            }
            put(heap[above], place);
            place = above;
        }
        put(node, place);
    }

    private void sink() {
        int node = heap[0];
        int place = 0;
        while (2 * place + 1 < size) {
            int below = 2 * place + 1;
            if (below + 1 < size && ranks[heap[below + 1]] < ranks[heap[below]]) {
                below++;
            }
            if (ranks[node] <= ranks[heap[below]]) {
                break;
            }
            put(heap[below], place);
            place = below;
        }
        put(node, place);
    }

    private void put(int node, int place) {
        heap[place] = node;
        places[node] = place;
    }
}
