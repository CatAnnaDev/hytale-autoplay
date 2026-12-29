package fr.catanna.autoplay.trial;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.command.system.CommandManager;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.logging.Level;

public final class Theatre {
    private static final long PERIOD_MILLIS = 100;
    private static final float PERIOD = PERIOD_MILLIS / 1000f;
    private static final float TRAVEL_SECONDS = 25;
    private static final String EXTENSION = ".trial";

    private final Path scripts;
    private final Path memory;
    private final ScheduledExecutorService timer;
    private final HytaleLogger logger;
    private final Rehearsal.Actor actor;
    private final Deque<String> programme = new ArrayDeque<>();
    private final AtomicBoolean busy = new AtomicBoolean();
    private Rehearsal current;
    private World stage;
    private World left;
    private String title;
    private String home;
    private float waited;
    private boolean opening;
    private int number;

    public Theatre(Path folder, Path memory, ScheduledExecutorService timer, HytaleLogger logger,
                   BiConsumer<PlayerRef, Boolean> turn, Function<Ref<EntityStore>, String> mode) {
        scripts = folder.resolve("trials");
        this.memory = memory;
        this.timer = timer;
        this.logger = logger;
        actor = new Rehearsal.Actor() {
            @Override
            public void turn(PlayerRef player, boolean on) {
                turn.accept(player, on);
            }

            @Override
            public String mode(Ref<EntityStore> ref) {
                return mode.apply(ref);
            }
        };
    }

    public void announce(PlayerRef player, String names) {
        boolean idle = programme.isEmpty() && current == null && !opening;
        programme.addAll(Arrays.asList(names.strip().split("\\s+")));
        if (idle) {
            home = Stage.of(player).getName();
            forget();
            timer.schedule(() -> run(player), PERIOD_MILLIS, TimeUnit.MILLISECONDS);
        }
    }

    public void cancel() {
        programme.clear();
        if (current != null) {
            current.abandon("cancelled");
        }
    }

    private void run(PlayerRef player) {
        try {
            if (!play(player)) {
                return;
            }
        } catch (IOException | RuntimeException failure) {
            opening = false;
            note("BROKEN " + failure);
            stage = null;
            current = null;
        }
        timer.schedule(() -> run(player), PERIOD_MILLIS, TimeUnit.MILLISECONDS);
    }

    private boolean play(PlayerRef player) throws IOException {
        if (opening) {
            return true;
        }
        if (current == null) {
            return raise(player);
        }
        if (!Stage.hosts(player, stage)) {
            waited += PERIOD;
            if (waited > TRAVEL_SECONDS) {
                current.abandon("the player never arrived");
            } else if (busy.compareAndSet(false, true)) {
                Stage.send(player, stage);
                timer.schedule(() -> busy.set(false), 1, TimeUnit.SECONDS);
            }
        } else {
            waited = 0;
            if (left != null) {
                Stage.close(left);
                left = null;
            }
        }
        if (!current.over()) {
            Rehearsal playing = current;
            stage.execute(() -> advance(playing));
            return true;
        }
        note(current.report());
        Stage.of(player).execute(() -> actor.turn(player, false));
        left = stage;
        current = null;
        return true;
    }

    private void advance(Rehearsal playing) {
        try {
            if (!playing.over()) {
                playing.advance(PERIOD);
            }
        } catch (RuntimeException failure) {
            playing.abandon(failure.toString());
        }
    }

    private boolean raise(PlayerRef player) throws IOException {
        if (programme.isEmpty()) {
            return dismiss(player);
        }
        title = programme.poll();
        waited = 0;
        Scene scene = Scene.parse(Files.readAllLines(scripts.resolve(title + EXTENSION)));
        World from = Stage.of(player);
        from.execute(() -> actor.turn(player, false));
        opening = true;
        Stage.open(Stage.PREFIX + title + "_" + System.currentTimeMillis() / 1000 + "_" + number++, scene.hour())
            .whenCompleteAsync((world, failure) -> {
                opening = false;
                if (failure != null) {
                    note("BROKEN " + failure);
                    return;
                }
                logger.at(Level.INFO).log("Autoplay trial begins: %s", title);
                stage = world;
                current = new Rehearsal(scene, player, world, actor);
            }, timer);
        return true;
    }

    private boolean dismiss(PlayerRef player) {
        World last = left;
        if (last != null && Stage.of(player) == last) {
            if (busy.compareAndSet(false, true)) {
                CommandManager.get().handleCommand(player, "tp world " + home);
                timer.schedule(() -> busy.set(false), 2, TimeUnit.SECONDS);
            }
            return true;
        }
        if (last != null) {
            Stage.close(last);
            left = null;
        }
        forget();
        logger.at(Level.INFO).log("Autoplay trials are over");
        return false;
    }

    private void note(String report) {
        logger.at(Level.INFO).log("Autoplay trial result %s: %s", title, report);
    }

    private void forget() {
        if (!Files.isDirectory(memory)) {
            return;
        }
        try (DirectoryStream<Path> traces = Files.newDirectoryStream(memory, Stage.PREFIX + "*")) {
            for (Path trace : traces) {
                Files.deleteIfExists(trace);
            }
        } catch (IOException failure) {
            logger.at(Level.WARNING).withCause(failure).log("Autoplay could not forget its trials");
        }
    }
}
