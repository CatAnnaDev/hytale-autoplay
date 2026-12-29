package fr.catanna.autoplay.items;

import java.util.ArrayList;
import java.util.List;

public record Horizon(List<String> near, List<String> distant) {
    private static final int AHEAD = 1;

    public static int stage(List<String> open) {
        return Agenda.stage(open);
    }

    public static List<String> current(List<String> open) {
        int stage = stage(open);
        return open.stream().filter(goal -> Goals.stage(goal) <= stage).toList();
    }

    public static Horizon of(List<String> open) {
        int limit = Agenda.stage(open) + AHEAD;
        List<String> near = new ArrayList<>();
        List<String> distant = new ArrayList<>();
        for (String goal : open) {
            (Goals.stage(goal) <= limit ? near : distant).add(goal);
        }
        return new Horizon(near, distant);
    }
}
