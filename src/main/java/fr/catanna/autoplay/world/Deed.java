package fr.catanna.autoplay.world;

import fr.catanna.autoplay.world.Blueprint.Box;
import fr.catanna.autoplay.world.Blueprint.Piece;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import org.joml.Vector3i;

public final class Deed {
    public enum Stage { NONE, OPEN, GROWING, BUILT }

    private static final int GROUNDS = 2;
    private static final int PREMISES = 16;
    private static final String NAME = "name";
    private static final String STAGE = "stage";
    private static final String PIECE = "piece";
    private static final String HOLLOW = "hollow";
    private static final String BERTH = "berth";
    private static final String PROP = "prop";
    private static final String RELIC = "relic";

    private final Path file;
    private final Executor writer;
    private final Set<Vector3i> props = new HashSet<>();
    private final Map<Vector3i, String> relics = new HashMap<>();
    private Stage stage = Stage.NONE;
    private Blueprint house;
    private Box box;
    private List<String> design = List.of();

    public Deed(Path file, Executor writer) {
        this.file = file;
        this.writer = writer;
        if (Files.exists(file)) {
            read();
        }
    }

    public Stage stage() {
        return stage;
    }

    public Blueprint house() {
        return house;
    }

    public Box box() {
        return box;
    }

    public Set<Vector3i> props() {
        return props;
    }

    public Map<Vector3i, String> relics() {
        return relics;
    }

    public boolean inhabited() {
        return stage == Stage.BUILT || stage == Stage.GROWING;
    }

    public List<Vector3i> berth() {
        return inhabited() ? house.berth() : List.of();
    }

    public boolean guards(Vector3i cell) {
        return box != null && box.contains(cell.x, cell.y, cell.z, GROUNDS);
    }

    public boolean home(Vector3i cell) {
        return inhabited() && box.contains(cell.x, cell.y, cell.z, PREMISES);
    }

    public boolean grounds(Vector3i cell) {
        return box != null && box.contains(cell.x, cell.y, cell.z, PREMISES);
    }

    public boolean covers(int x, int z) {
        return box != null && box.over(x, z, 1);
    }

    public void open(Blueprint plan) {
        begin(plan, Map.of(), Stage.OPEN);
    }

    public void grow(Blueprint plan, Map<Vector3i, String> leftovers) {
        begin(plan, leftovers, Stage.GROWING);
    }

    public void revise(Blueprint plan) {
        adopt(plan);
        design = describe(plan);
        save();
    }

    private void begin(Blueprint plan, Map<Vector3i, String> leftovers, Stage next) {
        adopt(plan);
        props.clear();
        relics.clear();
        relics.putAll(leftovers);
        design = describe(plan);
        mark(next);
    }

    public void mark(Stage next) {
        stage = next;
        if (next == Stage.BUILT) {
            relics.clear();
        }
        save();
    }

    public void prop(Vector3i cell) {
        if (props.add(new Vector3i(cell))) {
            save();
        }
    }

    public void unprop(Vector3i cell) {
        if (props.remove(cell)) {
            save();
        }
    }

    private void adopt(Blueprint plan) {
        house = plan;
        box = plan.box();
    }

    private static List<String> describe(Blueprint plan) {
        List<String> lines = new ArrayList<>();
        lines.add(NAME + '\t' + plan.name());
        for (Piece piece : plan.pieces()) {
            StringBuilder line = new StringBuilder(PIECE).append('\t').append(piece.item()).append('\t')
                .append(piece.rotation()).append('\t').append(text(piece.cell()));
            piece.covers().forEach(cover -> line.append('\t').append(text(cover)));
            lines.add(line.toString());
        }
        plan.hollow().forEach(cell -> lines.add(HOLLOW + '\t' + text(cell)));
        plan.berth().forEach(cell -> lines.add(BERTH + '\t' + text(cell)));
        return lines;
    }

    private static String text(Vector3i cell) {
        return cell.x + " " + cell.y + " " + cell.z;
    }

    private static Vector3i cell(String text) {
        String[] words = text.split(" ");
        return new Vector3i(Integer.parseInt(words[0]), Integer.parseInt(words[1]), Integer.parseInt(words[2]));
    }

    private void read() {
        String name = "";
        List<Piece> pieces = new ArrayList<>();
        Set<Vector3i> hollow = new HashSet<>();
        List<Vector3i> berth = new ArrayList<>();
        try {
            for (String line : Files.readAllLines(file)) {
                String[] words = line.split("\t");
                switch (words[0]) {
                    case NAME -> name = words[1];
                    case STAGE -> stage = Stage.valueOf(words[1]);
                    case PIECE -> {
                        List<Vector3i> covers = new ArrayList<>();
                        for (int index = 4; index < words.length; index++) {
                            covers.add(cell(words[index]));
                        }
                        pieces.add(new Piece(cell(words[3]), words[1], Integer.parseInt(words[2]), covers));
                    }
                    case HOLLOW -> hollow.add(cell(words[1]));
                    case BERTH -> berth.add(cell(words[1]));
                    case PROP -> props.add(cell(words[1]));
                    case RELIC -> relics.put(cell(words[2]), words[1]);
                    default -> throw new IllegalStateException("Unknown line in " + file + ": " + line);
                }
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
        adopt(new Blueprint(name, pieces, hollow, berth));
        design = describe(house);
    }

    private void save() {
        List<String> lines = new ArrayList<>(design.size() + props.size() + 1);
        lines.add(STAGE + '\t' + stage);
        lines.addAll(design);
        props.forEach(cell -> lines.add(PROP + '\t' + text(cell)));
        relics.forEach((cell, item) -> lines.add(RELIC + '\t' + item + '\t' + text(cell)));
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
