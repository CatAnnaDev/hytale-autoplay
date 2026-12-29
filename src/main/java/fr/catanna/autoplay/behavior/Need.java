package fr.catanna.autoplay.behavior;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

record Need(String label, double share, String detail) {
    private static final double URGENT = 0.25;
    private static final double SOON = 0.5;

    static String line(List<Need> needs) {
        return needs.stream().sorted(Comparator.comparingDouble(Need::share)).map(Need::describe)
            .collect(Collectors.joining("   "));
    }

    private String describe() {
        return (share < URGENT ? "!! " : share < SOON ? "! " : "") + label + " " + detail;
    }
}
