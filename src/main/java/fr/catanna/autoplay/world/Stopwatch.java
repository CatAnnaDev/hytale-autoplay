package fr.catanna.autoplay.world;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

public final class Stopwatch {
    private record Lap(int count, long total, long worst) {
        Lap plus(long nanos) {
            return new Lap(count + 1, total + nanos, Math.max(worst, nanos));
        }
    }

    private static final Lap NONE = new Lap(0, 0, 0);
    private static final int SHOWN = 6;
    private static final double MILLIS = 1e-6;
    private static final Map<String, Lap> LAPS = new HashMap<>();

    private Stopwatch() {}

    public static void lap(String label, long startedAt) {
        long spent = System.nanoTime() - startedAt;
        synchronized (LAPS) {
            LAPS.put(label, LAPS.getOrDefault(label, NONE).plus(spent));
        }
    }

    public static String digest() {
        synchronized (LAPS) {
            String text = LAPS.entrySet().stream()
                .sorted(Comparator.comparingLong(entry -> -entry.getValue().worst)).limit(SHOWN)
                .map(entry -> "%s %dx %.1f/%.1f".formatted(entry.getKey(), entry.getValue().count,
                    entry.getValue().total * MILLIS / entry.getValue().count, entry.getValue().worst * MILLIS))
                .collect(Collectors.joining(", "));
            LAPS.clear();
            return text;
        }
    }
}
