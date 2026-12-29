package fr.catanna.autoplay;

import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.universe.world.World;
import fr.catanna.autoplay.world.Dens;
import fr.catanna.autoplay.world.Hazards;
import fr.catanna.autoplay.behavior.Shared;
import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Census;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

final class Oracle {
    private static final String DEN = "den ";
    private static final String HAZARDS = "hazards";
    private static final double DEN_RANGE = 16000;
    private static final String CENSUS = "codex";
    private static final String WANT = "want ";
    private static final String RAID = "raid ";
    private static final String DISMISS = "want nothing";
    private static final int SHOWN = 12;

    private final Shared shared;
    private final Path folder;
    private final HytaleLogger logger;

    Oracle(Shared shared, Path folder, HytaleLogger logger) {
        this.shared = shared;
        this.folder = folder;
        this.logger = logger;
    }

    boolean answer(World world, String line) {
        if (line.equals(DISMISS)) {
            shared.behest().cancel();
            return true;
        }
        if (line.startsWith(RAID)) {
            shared.behest().assault(line.substring(RAID.length()));
            return true;
        }
        if (line.startsWith(WANT)) {
            order(line.substring(WANT.length()).split(" "));
            return true;
        }
        if (line.startsWith(DEN)) {
            String[] words = line.substring(DEN.length()).split(" ");
            CompletableFuture.runAsync(() -> locate(world, words[0], Integer.parseInt(words[1]), Integer.parseInt(words[2])))
                .exceptionally(failure -> {
                    logger.at(Level.WARNING).withCause(failure).log("Autoplay dens failed");
                    return null;
                });
            return true;
        }
        if (line.equals(HAZARDS)) {
            List<String> known = Hazards.known();
            logger.at(Level.INFO).log("Autoplay hazards: %d %s", known.size(), known);
            return true;
        }
        if (!line.equals(CENSUS)) {
            return false;
        }
        Almanac almanac = shared.almanac().join();
        long start = System.nanoTime();
        almanac.codex().survey(world, shared.memory()).thenRunAsync(() -> count(almanac, start))
            .exceptionally(failure -> {
                logger.at(Level.WARNING).withCause(failure).log("Autoplay codex failed");
                return null;
            });
        return true;
    }

    private void locate(World world, String name, int x, int z) {
        long start = System.nanoTime();
        List<Dens.Den> dens = Dens.around(world, name, x, z, DEN_RANGE);
        logger.at(Level.INFO).log("Autoplay dens %s: %d found in %d ms", name, dens.size(), (System.nanoTime() - start) / 1_000_000);
        if (dens.isEmpty()) {
            logger.at(Level.INFO).log("Autoplay dens known: %s", Dens.names(world));
        }
        for (Dens.Den den : dens.subList(0, Math.min(SHOWN, dens.size()))) {
            logger.at(Level.INFO).log("Autoplay den %s at %d %d, %d rooms %s", den.name(), den.x(), den.z(), den.rooms().size(),
                den.rooms().stream().map(room -> room.x + " " + room.y + " " + room.z).toList());
        }
    }

    private void order(String[] words) {
        if (Item.getAssetMap().getAsset(words[0]) == null) {
            logger.at(Level.INFO).log("Autoplay codex does not know %s", words[0]);
            return;
        }
        shared.behest().place(words[0], words.length > 1 ? Integer.parseInt(words[1]) : 1);
        shared.almanac().join().codex().ways(words[0]).forEach(way -> logger.at(Level.INFO).log(
            "Autoplay way to %s: %s", words[0], Census.brief(way)));
    }

    private void count(Almanac almanac, long start) {
        try {
            long charted = System.nanoTime();
            Census.Report report = Census.write(almanac, folder.resolve("codex.tsv"));
            logger.at(Level.INFO).log("Autoplay codex: %d places, %d items, %d reachable, %d planned, charted %.1f s, counted %.1f s",
                almanac.codex().gazetteer().size(), report.items(), report.reachable(), report.planned(),
                (charted - start) * 1e-9, (System.nanoTime() - charted) * 1e-9);
            for (Map.Entry<String, List<String>> blocked : report.blocked().entrySet()) {
                logger.at(Level.INFO).log("Autoplay codex %s: %d %s", blocked.getKey(), blocked.getValue().size(),
                    blocked.getValue().subList(0, Math.min(SHOWN, blocked.getValue().size())));
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
