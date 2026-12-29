package fr.catanna.autoplay.world;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public final class Gazetteer {
    public enum Kind { BLOCK, TROVE, LAIR }

    private static final String TAB = "\t";
    private static final Gazetteer BLANK = new Gazetteer();

    private final Map<Kind, Map<String, Set<Habitat>>> places = new HashMap<>();
    private final Map<Habitat, Habitat> shared = new HashMap<>();

    public Gazetteer() {
        for (Kind kind : Kind.values()) {
            places.put(kind, new HashMap<>());
        }
    }

    public static Gazetteer blank() {
        return BLANK;
    }

    void note(Kind kind, String name, Habitat habitat) {
        places.get(kind).computeIfAbsent(name, key -> new HashSet<>())
            .add(shared.computeIfAbsent(habitat, key -> key));
    }

    public Set<Habitat> of(Kind kind, String name) {
        return places.get(kind).getOrDefault(name, Set.of());
    }

    public Set<Habitat> of(Kind kind, Collection<String> names) {
        Set<Habitat> found = new HashSet<>();
        names.forEach(name -> found.addAll(of(kind, name)));
        return found;
    }

    public Set<String> names(Kind kind) {
        return places.get(kind).keySet();
    }

    public int size() {
        return places.values().stream().mapToInt(Map::size).sum();
    }

    void save(Path file, String edition) throws IOException {
        Files.createDirectories(file.getParent());
        try (BufferedWriter writer = Files.newBufferedWriter(file)) {
            writer.write(edition);
            writer.newLine();
            for (Map.Entry<Kind, Map<String, Set<Habitat>>> kind : places.entrySet()) {
                for (Map.Entry<String, Set<Habitat>> place : new TreeMap<>(kind.getValue()).entrySet()) {
                    for (Habitat habitat : place.getValue()) {
                        writer.write(String.join(TAB, kind.getKey().name(), place.getKey(), habitat.zone(), habitat.biome()));
                        writer.newLine();
                    }
                }
            }
        }
    }

    static Gazetteer load(Path file, String edition) throws IOException {
        if (!Files.exists(file)) {
            return null;
        }
        List<String> lines = Files.readAllLines(file);
        if (lines.isEmpty() || !lines.getFirst().equals(edition)) {
            return null;
        }
        Gazetteer gazetteer = new Gazetteer();
        for (String line : lines.subList(1, lines.size())) {
            String[] words = line.split(TAB, -1);
            gazetteer.note(Kind.valueOf(words[0]), words[1], new Habitat(words[2], words[3]));
        }
        return gazetteer;
    }
}
