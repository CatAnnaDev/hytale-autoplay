package fr.catanna.autoplay.trial;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.command.system.CommandManager;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

final class Rehearsal {
    interface Actor {
        void turn(PlayerRef player, boolean on);

        String mode(Ref<EntityStore> ref);
    }

    private static final int REACH = 64;
    private static final int SECTION = 32;
    private static final float SETTLING = 1.5f;
    private static final List<String> TIDYING = List.of("inventory clear", "player effect clear");
    private static final List<String> READYING = List.of("player stats set Health 400", "player stats set Stamina 10");

    private final Scene scene;
    private final PlayerRef player;
    private final World world;
    private final Actor actor;
    private final List<Scene.Event> pending;
    private final List<String> marks = new ArrayList<>();
    private CompletableFuture<Void> preparation;
    private boolean acting;
    private float clock;
    private float since;
    private int step;
    private String verdict;

    Rehearsal(Scene scene, PlayerRef player, World world, Actor actor) {
        this.scene = scene;
        this.player = player;
        this.world = world;
        this.actor = actor;
        pending = new ArrayList<>(scene.events());
    }

    boolean over() {
        return verdict != null;
    }

    String report() {
        return verdict + (marks.isEmpty() ? "" : " | " + String.join(" | ", marks));
    }

    void abandon(String reason) {
        verdict = "BROKEN " + reason;
    }

    void advance(float delta) {
        clock += delta;
        if (!Stage.present(player, world)) {
            if (acting) {
                abandon("the player left the stage");
            }
            return;
        }
        if (preparation == null) {
            preparation = prepare();
            return;
        }
        if (!preparation.isDone()) {
            return;
        }
        if (preparation.isCompletedExceptionally()) {
            abandon(String.valueOf(preparation.exceptionNow()));
            return;
        }
        if (!acting) {
            acting = true;
            clock = -SETTLING;
            return;
        }
        if (clock >= 0) {
            perform(delta);
        }
    }

    private void perform(float delta) {
        if (clock < delta) {
            actor.turn(player, true);
        }
        since += delta;
        for (Scene.Event event : List.copyOf(pending)) {
            if (event.step() == step && since >= event.delay()) {
                pending.remove(event);
                order(event.order());
            }
        }
        Witnessing witness = new Witnessing(world, player.getReference(), actor.mode(player.getReference()),
            clock);
        Check next = scene.steps().get(step);
        double measured = witness.measure(next);
        if (next.holds(measured)) {
            marks.add(String.format(Locale.ROOT, "%.1fs %s", clock, next));
            since = 0;
            if (++step == scene.steps().size()) {
                verdict = String.format(Locale.ROOT, "PASS in %.1fs", clock);
                return;
            }
        }
        for (Check ban : scene.bans()) {
            if (ban.holds(witness.measure(ban))) {
                verdict = String.format(Locale.ROOT, "FAIL at %.1fs, forbidden: %s, waiting for: %s", clock, ban, next);
                return;
            }
        }
        if (clock > scene.limit()) {
            verdict = String.format(Locale.ROOT, "FAIL after %.0fs, waiting for: %s, measured %.1f", clock, next, measured);
        }
    }

    private CompletableFuture<Void> prepare() {
        List<CompletableFuture<?>> sections = new ArrayList<>();
        for (int x = -REACH; x <= REACH; x += SECTION) {
            for (int z = -REACH; z <= REACH; z += SECTION) {
                for (int y = 0; y <= Props.GROUND + SECTION; y += SECTION) {
                    sections.add(world.getChunkStore().getChunkSectionReferenceAtBlockAsync(x, y, z));
                }
            }
        }
        CompletableFuture<Void> chain = CompletableFuture.allOf(sections.toArray(CompletableFuture[]::new))
            .thenRunAsync(() -> {
                Props props = new Props(world);
                scene.props().forEach(props::place);
            }, world);
        for (List<String> orders : List.of(TIDYING, scene.orders(), READYING)) {
            for (String order : orders) {
                chain = chain.thenCompose(done -> order(order));
            }
        }
        return chain;
    }

    private CompletableFuture<Void> order(String order) {
        return CommandManager.get().handleCommand(player, order);
    }
}
