package fr.catanna.autoplay.world;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Executor;

public final class Tally {
    public enum Count { SECONDS, BLOCKS_TRAVELLED, DEATHS, KILLS, BLOCKS_BROKEN, BLOCKS_PLACED, CRAFTS, DAMAGE_TAKEN,
        TEMPLE_VISITS }

    public record Action(String name, double seconds, int runs) {}

    private static final String COUNT = "count";
    private static final String ACTION = "action";

    private final Path file;
    private final Map<Count, Double> counts = new EnumMap<>(Count.class);
    private final Map<String, Action> actions = new TreeMap<>();

    public Tally(Path file) {
        this.file = file;
        if (Files.exists(file)) {
            read();
        }
    }

    public synchronized void add(Count count, double amount) {
        counts.merge(count, amount, Double::sum);
    }

    public synchronized double total(Count count) {
        return counts.getOrDefault(count, 0.0);
    }

    public synchronized void spend(String action, double seconds, boolean started) {
        actions.merge(action, new Action(action, seconds, started ? 1 : 0), (known, more) ->
            new Action(action, known.seconds + more.seconds, known.runs + more.runs));
    }

    public synchronized List<Action> favourites(int limit) {
        return actions.values().stream().sorted(Comparator.comparingDouble(Action::seconds).reversed())
            .limit(limit).toList();
    }

    public synchronized void save(Executor writer) {
        StringBuilder text = new StringBuilder();
        counts.forEach((count, total) -> text.append(COUNT).append('\t').append(count).append('\t')
            .append(total).append('\n'));
        actions.values().forEach(action -> text.append(ACTION).append('\t').append(action.name).append('\t')
            .append(action.seconds).append('\t').append(action.runs).append('\n'));
        writer.execute(() -> write(text));
    }

    private void read() {
        try {
            for (String line : Files.readAllLines(file)) {
                String[] words = line.split("\t");
                double amount = Double.parseDouble(words[2]);
                if (words[0].equals(COUNT)) {
                    counts.put(Count.valueOf(words[1]), amount);
                } else {
                    actions.put(words[1], new Action(words[1], amount, Integer.parseInt(words[3])));
                }
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private void write(CharSequence text) {
        try {
            Files.createDirectories(file.getParent());
            Path draft = file.resolveSibling(file.getFileName() + ".draft");
            Files.writeString(draft, text);
            Files.move(draft, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
