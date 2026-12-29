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
import java.util.TreeMap;
import java.util.concurrent.Executor;
import java.util.function.Predicate;
import org.joml.Vector3dc;
import org.joml.Vector3i;

public final class Chronicle {
    public record Grave(Vector3i place, long expiry, int tries) {}

    public static final String LOOTED = "looted";
    public static final String PAD = "pad";
    public static final String COMMUTE = "commute";

    private static final int REMEMBERED_GRAVES = 3;
    private static final double SAME_DANGER = 30;
    private static final String FIRST_BENCH = "Workbench";
    private static final double CAMP = 24;
    private static final String GRAVE = "grave";
    private static final String BASE = "base";

    private final Path file;
    private final Executor writer;
    private final Map<String, List<Vector3i>> bases = new TreeMap<>();
    private final Map<Vector3i, Integer> tiers = new HashMap<>();
    private final List<Grave> graves = new ArrayList<>();
    private final Deed deed;
    private final Hoard hoard;

    public Chronicle(Path file, Executor writer) {
        this.file = file;
        this.writer = writer;
        deed = new Deed(file.resolveSibling(file.getFileName() + ".house"), writer);
        hoard = new Hoard(file.resolveSibling(file.getFileName() + ".hoard"), writer);
        if (Files.exists(file)) {
            read();
        }
    }

    public Hoard hoard() {
        return hoard;
    }

    public Deed deed() {
        return deed;
    }

    public boolean knows(String kind, Vector3i place) {
        return places(kind).contains(place);
    }

    public List<Vector3i> places(String kind) {
        return bases.getOrDefault(kind, List.of());
    }

    public Set<String> kinds() {
        return bases.keySet();
    }

    public int bases() {
        return bases.keySet().stream().filter(Chronicle::settlement).mapToInt(kind -> places(kind).size()).sum();
    }

    public static boolean settlement(String kind) {
        return !kind.equals(LOOTED) && !kind.equals(PAD) && !kind.equals(COMMUTE);
    }

    public void remember(String kind, Vector3i place) {
        if (!knows(kind, place)) {
            bases.computeIfAbsent(kind, key -> new ArrayList<>()).add(new Vector3i(place));
            save();
        }
    }

    public int tier(Vector3i place) {
        return tiers.getOrDefault(place, 1);
    }

    public int rank(String kind) {
        Vector3i seat = seat(kind);
        return seat == null ? 1 : tier(seat);
    }

    public Vector3i seat(String kind) {
        Vector3i best = null;
        for (Vector3i place : places(kind)) {
            if (based(place) && (best == null || tier(place) > tier(best)
                || tier(place) == tier(best) && indoors(place) && !indoors(best))) {
                best = place;
            }
        }
        return best;
    }

    public Vector3i hearth() {
        List<Vector3i> benches = places(FIRST_BENCH);
        return deed.box() != null ? deed.box().min() : benches.isEmpty() ? null : benches.getFirst();
    }

    private boolean indoors(Vector3i place) {
        return deed.box() != null && deed.box().contains(place.x, place.y, place.z, 0);
    }

    public void grade(Vector3i place, int tier) {
        if (tier(place) != tier) {
            tiers.put(new Vector3i(place), tier);
            save();
        }
    }

    public void prune(String kind, Predicate<Vector3i> gone) {
        List<Vector3i> known = bases.get(kind);
        if (known == null) {
            return;
        }
        List<Vector3i> lost = known.stream().filter(gone).toList();
        if (known.removeAll(lost)) {
            lost.forEach(hoard::forget);
            tiers.keySet().removeIf(place -> bases.values().stream().noneMatch(places -> places.contains(place)));
            save();
        }
    }

    public Vector3i nearest(String kind, Vector3dc from, double range) {
        return nearest(kind, 1, from, range);
    }

    public boolean based(Vector3i place) {
        if (deed.box() != null) {
            return deed.grounds(place);
        }
        List<Vector3i> benches = places(FIRST_BENCH);
        return benches.isEmpty() || benches.getFirst().distance(place) <= CAMP;
    }

    public Vector3i nearest(String kind, int tier, Vector3dc from, double range) {
        return nearest(kind, tier, from, range, place -> true);
    }

    public Vector3i nearest(String kind, int tier, Vector3dc from, double range, Predicate<Vector3i> fits) {
        Vector3i best = null;
        double closest = range * range;
        for (Vector3i place : places(kind)) {
            double distance = from.distanceSquared(place.x, place.y, place.z);
            if (distance <= closest && tier(place) >= tier && fits.test(place)) {
                best = place;
                closest = distance;
            }
        }
        return best;
    }

    public List<Grave> graves() {
        return graves;
    }

    public void mourn(Vector3dc position, long expiry) {
        if (position.y() < 0) {
            return;
        }
        Vector3i place = new Vector3i((int) Math.floor(position.x()), (int) Math.floor(position.y()),
            (int) Math.floor(position.z()));
        int tries = 0;
        for (int index = 0; index < graves.size(); index++) {
            Grave grave = graves.get(index);
            if (grave.place.distance(place) <= SAME_DANGER) {
                graves.set(index, new Grave(grave.place, grave.expiry, grave.tries + 1));
                tries = Math.max(tries, grave.tries + 1);
            }
        }
        graves.addFirst(new Grave(place, expiry, tries));
        while (graves.size() > REMEMBERED_GRAVES) {
            graves.removeLast();
        }
        save();
    }

    public void close(Predicate<Grave> settled) {
        if (graves.removeIf(settled)) {
            save();
        }
    }

    private void read() {
        try {
            for (String line : Files.readAllLines(file)) {
                String[] words = line.split("\t");
                Vector3i place =
                    new Vector3i(Integer.parseInt(words[2]), Integer.parseInt(words[3]), Integer.parseInt(words[4]));
                if (words[0].equals(BASE)) {
                    bases.computeIfAbsent(words[1], key -> new ArrayList<>()).add(place);
                    if (words.length > 5) {
                        tiers.put(place, Integer.parseInt(words[5]));
                    }
                } else {
                    graves.add(new Grave(place, Long.parseLong(words[1]), Integer.parseInt(words[5])));
                }
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private void save() {
        List<String> lines = new ArrayList<>();
        bases.forEach((kind, places) -> places.forEach(place ->
            lines.add("%s\t%s\t%d\t%d\t%d\t%d".formatted(
                BASE, kind, place.x, place.y, place.z, tier(place)))));
        graves.forEach(grave -> lines.add("%s\t%d\t%d\t%d\t%d\t%d".formatted(
            GRAVE, grave.expiry, grave.place.x, grave.place.y, grave.place.z, grave.tries)));
        writer.execute(() -> write(lines));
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
