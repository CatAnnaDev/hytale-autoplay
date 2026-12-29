package fr.catanna.autoplay;

import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

final class Drill {
    private final List<int[]> course;
    private int next;
    private boolean headed;

    private Drill(List<int[]> course) {
        this.course = course;
    }

    static Drill load(Path file) {
        if (!Files.isRegularFile(file)) {
            return new Drill(List.of());
        }
        try {
            return new Drill(Files.readAllLines(file).stream().filter(line -> !line.isBlank())
                .map(line -> Arrays.stream(line.strip().split(" ")).mapToInt(Integer::parseInt).toArray()).toList());
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    boolean run(float delta, Self self, Navigation legs) {
        if (next >= course.size()) {
            return false;
        }
        if (!headed) {
            headed = legs.head(self.position(), course.get(next)[0], course.get(next)[1]);
        }
        if (legs.go(delta, self) != Navigation.Progress.MOVING) {
            next++;
            headed = false;
        }
        return true;
    }

    String stage() {
        return next < course.size() ? "Drill" + next : "";
    }
}
