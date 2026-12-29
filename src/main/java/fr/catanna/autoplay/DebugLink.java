package fr.catanna.autoplay;

import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.command.system.CommandManager;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.behavior.Shared;
import fr.catanna.autoplay.world.Column;
import fr.catanna.autoplay.trial.Theatre;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

final class DebugLink {
    private static final long PERIOD_MILLIS = 200;
    private static final String COLUMN = "column ";
    private static final String TRIAL = "trial ";
    private static final String CANCEL = "trial cancel";
    private static final String ON = "on";
    private static final String OFF = "off";

    private final Path inbox;
    private final Path taken;
    private final HytaleLogger logger;
    private final ComponentType<EntityStore, Autopilot> type;

    private final Theatre theatre;
    private final Oracle oracle;

    private DebugLink(Path folder, Path memory, ScheduledExecutorService timer, HytaleLogger logger,
                      ComponentType<EntityStore, Autopilot> type, Shared shared) {
        oracle = new Oracle(shared, folder, logger);
        this.type = type;
        inbox = folder.resolve("commands.txt");
        taken = folder.resolve("commands.taken");
        this.logger = logger;
        theatre = new Theatre(folder, memory, timer, logger, this::turn, this::mode);
    }

    static void openIfPresent(Path folder, Path memory, ScheduledExecutorService timer, HytaleLogger logger,
                              ComponentType<EntityStore, Autopilot> type, Shared shared) {
        if (Files.isDirectory(folder)) {
            DebugLink link = new DebugLink(folder, memory, timer, logger, type, shared);
            timer.scheduleWithFixedDelay(link::poll, PERIOD_MILLIS, PERIOD_MILLIS, TimeUnit.MILLISECONDS);
            logger.at(Level.INFO).log("Autoplay debug link open");
        }
    }

    private void poll() {
        Collection<PlayerRef> players = Universe.get().getPlayers();
        if (players.isEmpty() || !Files.exists(inbox)) {
            return;
        }
        try {
            Files.move(inbox, taken, StandardCopyOption.REPLACE_EXISTING);
            for (String line : Files.readAllLines(taken)) {
                if (!line.isBlank()) {
                    logger.at(Level.INFO).log("Autoplay debug runs: %s", line);
                    run(players.iterator().next(), line.strip());
                }
            }
        } catch (IOException failure) {
            logger.at(Level.WARNING).withCause(failure).log("Autoplay debug link could not read its commands");
        }
    }

    private void turn(PlayerRef player, boolean on) {
        Ref<EntityStore> ref = player.getReference();
        if (ref != null && ref.isValid() && (ref.getStore().getComponent(ref, type) != null) != on) {
            CommandManager.get().handleCommand(player, "autoplay");
        }
    }

    private String mode(Ref<EntityStore> ref) {
        Autopilot autopilot = ref.getStore().getComponent(ref, type);
        return autopilot == null ? "" : autopilot.mode();
    }

    private void run(PlayerRef player, String line) {
        if (line.equals(CANCEL)) {
            theatre.cancel();
            return;
        }
        if (line.startsWith(TRIAL)) {
            theatre.announce(player, line.substring(TRIAL.length()));
            return;
        }
        World world = Universe.get().getWorld(player.getWorldUuid());
        if (world != null && (line.equals(ON) || line.equals(OFF))) {
            world.execute(() -> turn(player, line.equals(ON)));
            return;
        }
        if (world != null && oracle.answer(world, line)) {
            return;
        }
        if (!line.startsWith(COLUMN) || world == null) {
            CommandManager.get().handleCommand(player, line);
            return;
        }
        String[] place = line.substring(COLUMN.length()).split(" ");
        int x = Integer.parseInt(place[0]);
        int z = Integer.parseInt(place[1]);
        world.execute(() -> logger.at(Level.INFO).log("Autoplay column %d %d: %s", x, z, Column.describe(world, x, z)));
    }
}
