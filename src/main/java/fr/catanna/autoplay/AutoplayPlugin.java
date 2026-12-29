package fr.catanna.autoplay;

import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.items.Census;
import fr.catanna.autoplay.items.Goals;
import fr.catanna.autoplay.items.Planner;
import fr.catanna.autoplay.motion.Rehearsal;
import fr.catanna.autoplay.behavior.Behest;
import fr.catanna.autoplay.behavior.Shared;
import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.world.Tally;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

public final class AutoplayPlugin extends JavaPlugin {
    private static final long SHUTDOWN_SECONDS = 2;

    private final CompletableFuture<Almanac> almanac = new CompletableFuture<>();
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(
        Thread.ofPlatform().name("autoplay-timer").daemon().factory());

    private Shared shared;
    private Tally tally;
    private Recorder recorder;
    private ComponentType<EntityStore, Autopilot> type;

    public AutoplayPlugin(JavaPluginInit init) {
        super(init);
    }

    @Override
    protected void setup() {
        Path memory = getDataDirectory().resolve("memory");
        tally = new Tally(memory.resolve("statistics.tsv"));
        shared = new Shared(almanac, timer, memory, tally, new Behest(memory.resolve("orders.tsv")));
        recorder = new Recorder(getDataDirectory().resolve("debug"), getLogger());
        type =
            getEntityStoreRegistry().registerComponent(Autopilot.class, () -> new Autopilot(shared));
        getEntityStoreRegistry().registerSystem(new AutopilotSystem(type, getLogger(), recorder));
        getEntityStoreRegistry().registerSystem(
            new Observer(type, getDataDirectory().resolve("debug"), getLogger(), tally));
        getEntityStoreRegistry().registerSystem(new Tumble(type, getLogger()));
        getEntityStoreRegistry().registerSystem(new Wounds(type, getLogger(), tally));
        List.of(new Ledger.Broken(type, tally), new Ledger.Placed(type, tally), new Ledger.Crafted(type, tally),
            new Ledger.Killed(type, tally, getLogger())).forEach(getEntityStoreRegistry()::registerSystem);
        getCommandRegistry().registerCommand(new AutoplayCommand(type, shared));
    }

    @Override
    protected void start() {
        DebugLink.openIfPresent(getDataDirectory().resolve("debug"), getDataDirectory().resolve("memory"), timer,
            getLogger(), type, shared);
        CompletableFuture.supplyAsync(Almanac::compile).whenComplete((found, failure) -> {
            if (failure != null) {
                getLogger().at(Level.SEVERE).withCause(failure).log("Autoplay could not read drops and recipes");
                almanac.completeExceptionally(failure);
                return;
            }
            Rehearsal.run(() -> new Planner(found, Census.EMPTY).next(Goals.PROGRESSION));
            almanac.complete(found);
            getLogger().at(Level.INFO).log("Autoplay knows %d recipes, gathers %d items and hunts for %d",
                found.size(), found.sources().size(), found.spoils().size());
        });
    }

    @Override
    protected void shutdown() {
        if (recorder != null) {
            recorder.close();
        }
        if (tally != null) {
            tally.save(timer);
        }
        timer.shutdown();
        try {
            if (!timer.awaitTermination(SHUTDOWN_SECONDS, TimeUnit.SECONDS)) {
                timer.shutdownNow();
            }
        } catch (InterruptedException interruption) {
            timer.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
