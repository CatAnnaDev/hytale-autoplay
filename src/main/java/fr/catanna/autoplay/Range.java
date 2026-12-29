package fr.catanna.autoplay;

import fr.catanna.autoplay.behavior.Shared;
import fr.catanna.autoplay.combat.Foe;
import fr.catanna.autoplay.combat.Herds;
import fr.catanna.autoplay.combat.Weapons;
import fr.catanna.autoplay.motion.Body;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Locale;
import org.joml.Vector3dc;

final class Range {
    private static final double NEAREST = 4;
    private static final double FARTHEST = 28;
    private static final double CHEST = 0.7;

    private final boolean open;
    private final Path tracks;
    private final Shared shared;
    private final Herds herds = new Herds();
    private final Weapons weapons;
    private Foe target;

    Range(Path debugFolder, Shared shared, Body body) {
        open = Files.isRegularFile(debugFolder.resolve("range"));
        tracks = debugFolder.resolve("range.tsv");
        this.shared = shared;
        weapons = new Weapons(body);
    }

    boolean run(float delta, Self self, Navigation legs) {
        if (!open || !shared.almanac().isDone()) {
            return false;
        }
        weapons.observe(self);
        List<Foe> seen = herds.spot(self, shared.almanac().join().spoils(), FARTHEST);
        record(seen);
        target = seen.stream().filter(foe -> foe.distance() > NEAREST && visible(self, legs, foe.position()))
            .reduce(null, (best, foe) -> best == null || target != null && foe.ref().equals(target.ref()) ? foe : best);
        if (target == null || !weapons.shoot(delta, self, legs.terrain(), target, target.distance(), true)) {
            legs.rest(self);
        }
        return true;
    }

    private static boolean visible(Self self, Navigation legs, Vector3dc place) {
        return legs.terrain().visible(self.position().x(), self.position().y() + Self.EYE_HEIGHT, self.position().z(),
            (int) Math.floor(place.x()), (int) Math.floor(place.y() + CHEST), (int) Math.floor(place.z()));
    }

    private void record(List<Foe> seen) {
        StringBuilder lines = new StringBuilder();
        for (Foe foe : seen) {
            lines.append(String.format(Locale.ROOT, "%d\t%s\t%d\t%.3f\t%.3f\t%.3f\t%.1f%n", System.nanoTime() / 1000,
                foe.name(), foe.ref().getIndex(), foe.position().x(), foe.position().y(), foe.position().z(),
                foe.distance()));
        }
        try {
            Files.writeString(tracks, lines, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
