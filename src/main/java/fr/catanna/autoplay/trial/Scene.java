package fr.catanna.autoplay.trial;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

record Scene(int hour, float limit, List<List<String>> props, List<String> orders, List<Event> events,
             List<Check> steps, List<Check> bans) {
    record Event(int step, float delay, String order) {}

    private static final int NOON = 12;
    private static final float PATIENCE = 60;

    static Scene parse(List<String> lines) {
        int hour = NOON;
        float limit = PATIENCE;
        List<List<String>> props = new ArrayList<>();
        List<String> orders = new ArrayList<>();
        List<Event> events = new ArrayList<>();
        List<Check> steps = new ArrayList<>();
        List<Check> bans = new ArrayList<>();
        for (String line : lines) {
            if (line.isBlank()) {
                continue;
            }
            String[] parts = line.strip().split("\\s+", 2);
            String rest = parts.length > 1 ? parts[1] : "";
            switch (parts[0]) {
                case "about" -> {}
                case "hour" -> hour = Integer.parseInt(rest);
                case "limit" -> limit = Float.parseFloat(rest);
                case "run" -> orders.add(rest);
                case "give" -> orders.add(gift(rest));
                case "spawn" -> orders.add(arrival(rest));
                case "after" -> events.add(event(steps.size(), rest));
                case "expect" -> steps.add(Check.parse(rest));
                case "forbid" -> bans.add(Check.parse(rest));
                case "fill", "block", "fluid", "prefab", "chest" -> props.add(Arrays.asList(line.strip().split("\\s+")));
                default -> throw new IllegalArgumentException("unknown cue " + line);
            }
        }
        if (steps.isEmpty()) {
            throw new IllegalArgumentException("a scene expects at least one step");
        }
        return new Scene(hour, limit, props, orders, events, steps, bans);
    }

    private static Event event(int step, String text) {
        String[] parts = text.split("\\s+", 3);
        return new Event(step, Float.parseFloat(parts[0]), switch (parts[1]) {
            case "give" -> gift(parts[2]);
            case "spawn" -> arrival(parts[2]);
            case "run" -> parts[2];
            default -> throw new IllegalArgumentException("unknown event " + text);
        });
    }

    private static String gift(String text) {
        String[] parts = text.split("\\s+");
        return "give " + parts[0] + (parts.length > 1 ? " --quantity=" + parts[1] : "");
    }

    private static String arrival(String text) {
        String[] parts = text.split("\\s+");
        return "npc spawn %s --posOffset=%s,%s,%s --spawnOnGround".formatted(parts[0], parts[1], parts[2], parts[3]);
    }
}
