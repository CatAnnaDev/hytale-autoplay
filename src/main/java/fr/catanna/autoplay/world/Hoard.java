package fr.catanna.autoplay.world;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import org.joml.Vector3i;

public final class Hoard {
    public enum Kind { CHEST, CACHE, OVEN }

    public record Good(String item, int quantity, double durability, double soundness, boolean ready) {}

    public record Store(Kind kind, List<Good> goods, int free) {}

    public record Cooking(Vector3i site, String output, int times, long readyAt) {}

    private static final String STORE = "store";
    private static final String GOOD = "good";
    private static final String COOKING = "cooking";

    private final Path file;
    private final Executor writer;
    private final Map<Vector3i, Store> stores = new HashMap<>();
    private List<Cooking> cookings = List.of();

    public Hoard(Path file, Executor writer) {
        this.file = file;
        this.writer = writer;
        if (Files.exists(file)) {
            read();
        }
    }

    public Set<Vector3i> places() {
        return stores.keySet();
    }

    public Store at(Vector3i place) {
        return stores.get(place);
    }

    public void note(Vector3i place, Store store) {
        if (!store.equals(stores.get(place))) {
            stores.put(new Vector3i(place), store);
            save();
        }
    }

    public void forget(Vector3i place) {
        if (stores.remove(place) != null) {
            save();
        }
    }

    public int ready(Vector3i place, String item) {
        Store store = stores.get(place);
        int total = 0;
        for (Good good : store == null ? List.<Good>of() : store.goods) {
            total += good.ready && good.item.equals(item) ? good.quantity : 0;
        }
        return total;
    }

    public int items() {
        int total = 0;
        for (Store store : stores.values()) {
            for (Good good : store.goods) {
                total += good.quantity;
            }
        }
        return total;
    }

    public List<Cooking> cookings() {
        return cookings;
    }

    public void cook(List<Cooking> current) {
        if (!current.equals(cookings)) {
            cookings = List.copyOf(current);
            save();
        }
    }

    private void read() {
        try {
            List<Good> goods = List.of();
            for (String line : Files.readAllLines(file)) {
                String[] words = line.split("\t");
                switch (words[0]) {
                    case STORE -> {
                        goods = new ArrayList<>();
                        stores.put(place(words, 2),
                            new Store(Kind.valueOf(words[1]), goods, Integer.parseInt(words[5])));
                    }
                    case GOOD -> goods.add(new Good(words[1], Integer.parseInt(words[2]), Double.parseDouble(words[3]),
                        Double.parseDouble(words[4]), Boolean.parseBoolean(words[5])));
                    case COOKING -> {
                        List<Cooking> known = new ArrayList<>(cookings);
                        known.add(new Cooking(place(words, 2), words[1], Integer.parseInt(words[5]),
                            Long.parseLong(words[6])));
                        cookings = List.copyOf(known);
                    }
                    default -> throw new IOException("unknown line " + line);
                }
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static Vector3i place(String[] words, int from) {
        return new Vector3i(Integer.parseInt(words[from]), Integer.parseInt(words[from + 1]),
            Integer.parseInt(words[from + 2]));
    }

    private void save() {
        List<String> lines = new ArrayList<>();
        stores.forEach((place, store) -> {
            lines.add(String.join("\t", STORE, store.kind.name(), spell(place), String.valueOf(store.free)));
            for (Good good : store.goods) {
                lines.add(String.join("\t", GOOD, good.item, String.valueOf(good.quantity),
                    String.valueOf(good.durability), String.valueOf(good.soundness), String.valueOf(good.ready)));
            }
        });
        for (Cooking cooking : cookings) {
            lines.add(String.join("\t", COOKING, cooking.output, spell(cooking.site), String.valueOf(cooking.times),
                String.valueOf(cooking.readyAt)));
        }
        writer.execute(() -> write(lines));
    }

    private static String spell(Vector3i place) {
        return place.x + "\t" + place.y + "\t" + place.z;
    }

    private void write(List<String> lines) {
        try {
            Files.createDirectories(file.getParent());
            Path draft = file.resolveSibling(file.getFileName() + ".draft");
            Files.write(draft, lines);
            Files.move(draft, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
