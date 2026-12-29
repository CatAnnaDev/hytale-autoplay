package fr.catanna.autoplay;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.tick.EntityTickingSystem;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.protocol.MovementStates;
import com.hypixel.hytale.server.core.entity.damage.DamageDataComponent;
import com.hypixel.hytale.server.core.entity.movement.MovementStatesComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.motion.Breath;
import fr.catanna.autoplay.world.Tally;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.logging.Level;
import org.joml.Vector3dc;

final class Observer extends EntityTickingSystem<EntityStore> {
    private static final float TRACK_SECONDS = 0.25f;
    private static final int TRAIL = 40;
    private static final double DROP = 4;
    private static final double HOP = 0.5;

    private final ComponentType<EntityStore, Autopilot> bot;
    private final HytaleLogger logger;
    private final boolean enabled;
    private final Path tracker;
    private float untilTrack;
    private final ArrayDeque<String> trail = new ArrayDeque<>(TRAIL);
    private final Query<EntityStore> query = Query.and(PlayerRef.getComponentType(),
        TransformComponent.getComponentType(), MovementStatesComponent.getComponentType(),
        EntityStatMap.getComponentType());
    private boolean sprinting;
    private boolean mantling;
    private boolean grounded = true;
    private double takeoff;
    private double peak;
    private float health;
    private float airborne;
    private final Tally tally;
    private final Pulse mining = new Pulse("broke", Tally.Count.BLOCKS_BROKEN);
    private final Pulse laying = new Pulse("laid", Tally.Count.BLOCKS_PLACED);

    Observer(ComponentType<EntityStore, Autopilot> bot, Path debugFolder, HytaleLogger logger, Tally tally) {
        this.tally = tally;
        this.bot = bot;
        this.logger = logger;
        enabled = Files.isDirectory(debugFolder);
        tracker = debugFolder.resolve("position.txt");
    }

    @Override
    public Query<EntityStore> getQuery() {
        return query;
    }

    @Override
    public boolean isParallel(int first, int second) {
        return false;
    }

    @Override
    public void tick(float delta, int index, ArchetypeChunk<EntityStore> chunk, Store<EntityStore> store,
                     CommandBuffer<EntityStore> commands) {
        if (!enabled) {
            return;
        }
        MovementStates states =
            chunk.getComponent(index, MovementStatesComponent.getComponentType()).getMovementStates();
        track(delta, chunk.getComponent(index, TransformComponent.getComponentType()).getPosition());
        double height = chunk.getComponent(index, TransformComponent.getComponentType()).getPosition().y();
        if (states.sprinting != sprinting || states.mantling != mantling) {
            logger.at(Level.INFO).log("Autoplay observes %s: sprint %s, mantle %s, stamina %.2f, height %.2f, risen %.2f",
                chunk.getComponent(index, bot) == null ? "human" : "bot", states.sprinting, states.mantling,
                Breath.left(chunk.getComponent(index, EntityStatMap.getComponentType())), height, height - takeoff);
        }
        float now = chunk.getComponent(index, EntityStatMap.getComponentType())
            .get(DefaultEntityStatTypes.getHealth()).get();
        DamageDataComponent wounds = store.getComponent(chunk.getReferenceTo(index),
            DamageDataComponent.getComponentType());
        if (now < health) {
            logger.at(Level.INFO).log("Autoplay observes: hurt %.1f at height %.1f, fell %.1f, guard %s, stamina %.1f",
                health - now, height, Math.max(0, peak - height),
                wounds != null && wounds.getCurrentWielding() != null,
                Breath.left(chunk.getComponent(index, EntityStatMap.getComponentType())));
        }
        if (now < health && peak - height > DROP) {
            logger.at(Level.INFO).log("Autoplay observes the way down: %s", String.join(" | ", trail));
        }
        health = now;
        if (states.onGround && !grounded && height - takeoff > 1.5) {
            logger.at(Level.INFO).log("Autoplay observes %s: landed %.2f higher",
                chunk.getComponent(index, bot) == null ? "human" : "bot", height - takeoff);
        }
        mining.beat(delta);
        laying.beat(delta);
        airborne += delta;
        if (states.onGround && !grounded && peak - takeoff > HOP) {
            logger.at(Level.INFO).log("Autoplay observes: jump rose %.2f, ended %.2f higher after %.2f s",
                peak - takeoff, height - takeoff, airborne);
        }
        airborne = states.onGround ? 0 : airborne;
        peak = states.onGround ? height : Math.max(peak, height);
        if (states.onGround) {
            takeoff = height;
        }
        sprinting = states.sprinting;
        mantling = states.mantling;
        grounded = states.onGround;
    }

    private final class Pulse {
        private final String deed;
        private final Tally.Count count;
        private double seen = Double.NaN;
        private float since;

        Pulse(String deed, Tally.Count count) {
            this.deed = deed;
            this.count = count;
        }

        void beat(float delta) {
            double total = tally.total(count);
            since += delta;
            if (total > seen) {
                logger.at(Level.INFO).log("Autoplay observes: %s a block %.2f s after the last", deed, since);
            }
            since = total == seen ? since : 0;
            seen = total;
        }
    }

    private void track(float delta, Vector3dc position) {
        untilTrack -= delta;
        if (untilTrack > 0) {
            return;
        }
        untilTrack = TRACK_SECONDS;
        String spot = "%.2f %.2f %.2f".formatted(position.x(), position.y(), position.z());
        if (trail.size() == TRAIL) {
            trail.removeFirst();
        }
        trail.addLast(spot);
        try {
            Files.writeString(tracker, spot);
        } catch (IOException failure) {
            logger.at(Level.WARNING).withCause(failure).log("Autoplay could not track the player");
        }
    }
}
