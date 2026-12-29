package fr.catanna.autoplay.behavior;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

final class Shortages {
    enum Remedy { WAIT, OMIT, REPLACE }

    private static final int MAX_FITTING = 3;
    private static final int MAX_MATERIAL = 8;

    private final Map<String, Integer> misses = new HashMap<>();
    private final Set<String> barred = new HashSet<>();

    Set<String> barred() {
        return barred;
    }

    void met(String item) {
        misses.remove(item);
    }

    Remedy miss(String item, boolean fitting) {
        if (misses.merge(item, 1, Integer::sum) < (fitting ? MAX_FITTING : MAX_MATERIAL)) {
            return Remedy.WAIT;
        }
        misses.remove(item);
        if (fitting) {
            barred.add(item);
        }
        return fitting ? Remedy.OMIT : Remedy.REPLACE;
    }

    void clear() {
        misses.clear();
        barred.clear();
    }
}
