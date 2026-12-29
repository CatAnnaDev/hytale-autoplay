package fr.catanna.autoplay.world;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.Executor;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.joml.Vector3dc;

public final class Geography {
    private static final int FORMAT = 1;
    private static final long SAVE_NANOS = 30_000_000_000L;
    private static final Logger LOGGER = Logger.getLogger(Geography.class.getName());

    private final Chart chart;
    private final Footpaths paths;
    private final Path file;
    private final Executor writer;
    private long savedAt = System.nanoTime();

    private Geography(Chart chart, Footpaths paths, Path file, Executor writer) {
        this.chart = chart;
        this.paths = paths;
        this.file = file;
        this.writer = writer;
    }

    public static Geography fleeting() {
        return new Geography(new Chart(), new Footpaths(), null, null);
    }

    public static Geography open(Path file, Executor writer) {
        Chart chart = new Chart();
        Footpaths paths = new Footpaths();
        if (Files.exists(file)) {
            try (DataInputStream in = new DataInputStream(
                new BufferedInputStream(new GZIPInputStream(Files.newInputStream(file))))) {
                if (in.readInt() == FORMAT) {
                    chart.read(in);
                    paths.read(in);
                }
            } catch (IOException | RuntimeException failure) {
                LOGGER.log(Level.WARNING, "Autoplay forgets an unreadable map, " + file, failure);
                chart = new Chart();
                paths = new Footpaths();
            }
        }
        return new Geography(chart, paths, file, writer);
    }

    public Chart chart() {
        return chart;
    }

    public Footpaths paths() {
        return paths;
    }

    public void follow(Self self, Terrain terrain) {
        if (self.settled()) {
            Vector3dc position = self.position();
            paths.tread(position, () -> !Cover.buried(terrain, (int) Math.floor(position.x()),
                (int) Math.floor(position.y()), (int) Math.floor(position.z())));
        }
        if (file != null && System.nanoTime() - savedAt > SAVE_NANOS) {
            savedAt = System.nanoTime();
            save();
        }
    }

    void save() {
        if (chart.settle() | paths.settle()) {
            writer.execute(this::write);
        }
    }

    private void write() {
        Path draft = file.resolveSibling(file.getFileName() + ".draft");
        try {
            Files.createDirectories(file.getParent());
            try (DataOutputStream out = new DataOutputStream(
                new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(draft))))) {
                out.writeInt(FORMAT);
                chart.write(out);
                paths.write(out);
            }
            Files.move(draft, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException failure) {
            LOGGER.log(Level.WARNING, "Autoplay could not save its map, " + file, failure);
        }
    }
}
