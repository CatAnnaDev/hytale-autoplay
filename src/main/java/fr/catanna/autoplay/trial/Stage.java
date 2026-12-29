package fr.catanna.autoplay.trial;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.math.vector.Transform;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.modules.entity.teleport.Teleport;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.WorldConfig;
import com.hypixel.hytale.server.core.universe.world.spawn.GlobalSpawnProvider;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.universe.world.worldgen.provider.FlatWorldGenProvider;
import com.hypixel.hytale.server.core.universe.world.worldgen.provider.FlatWorldGenProvider.Layer;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import org.joml.Vector3d;

final class Stage {
    static final String PREFIX = "trial_";

    private static final String ENVIRONMENT = "Unknown";
    private static final Instant MIDNIGHT = Instant.parse("0001-01-01T00:00:00Z");
    private static final int DIRT = Props.GROUND - 4;
    private static final Vector3d START = new Vector3d(0.5, Props.GROUND, 0.5);

    private Stage() {}

    static CompletableFuture<World> open(String name, int hour) {
        WorldConfig config = new WorldConfig();
        config.setDisplayName(name);
        config.setWorldGenProvider(new FlatWorldGenProvider(FlatWorldGenProvider.DEFAULT_TINT, new Layer[] {
            new Layer(0, 1, ENVIRONMENT, "Rock_Bedrock"), new Layer(1, DIRT, ENVIRONMENT, "Rock_Stone"),
            new Layer(DIRT, Props.GROUND - 1, ENVIRONMENT, "Soil_Dirt"),
            new Layer(Props.GROUND - 1, Props.GROUND, ENVIRONMENT, "Soil_Grass")}));
        config.setSpawnProvider(new GlobalSpawnProvider(new Transform(START, new Rotation3f())));
        config.setGameTime(MIDNIGHT.plus(Duration.ofHours(hour)));
        config.setSpawningNPC(false);
        config.setCanSaveChunks(false);
        config.setDeleteOnRemove(true);
        config.setDeleteOnUniverseStart(true);
        return Universe.get().makeWorld(name, Universe.get().validateWorldPath(name), config);
    }

    static World of(PlayerRef player) {
        return Universe.get().getWorld(player.getWorldUuid());
    }

    static void send(PlayerRef player, World target) {
        World current = of(player);
        current.execute(() -> {
            Ref<EntityStore> ref = player.getReference();
            if (ref == null || !ref.isValid() || current == target) {
                return;
            }
            Store<EntityStore> store = ref.getStore();
            if (store.getComponent(ref, DeathComponent.getComponentType()) != null) {
                DeathComponent.respawn(store, ref);
            } else if (store.getComponent(ref, Teleport.getComponentType()) == null) {
                store.addComponent(ref, Teleport.getComponentType(),
                    Teleport.createForPlayer(target, START, new Rotation3f()));
            }
        });
    }

    static boolean hosts(PlayerRef player, World world) {
        Ref<EntityStore> ref = player.getReference();
        return ref != null && ref.isValid() && ref.getStore() == world.getEntityStore().getStore();
    }

    static boolean present(PlayerRef player, World world) {
        if (!hosts(player, world)) {
            return false;
        }
        Ref<EntityStore> ref = player.getReference();
        Player body = ref.getStore().getComponent(ref, Player.getComponentType());
        return body != null && !body.isWaitingForClientReady();
    }

    static void close(World world) {
        if (world.getName().startsWith(PREFIX)) {
            Universe.get().removeWorldAsync(world.getName());
        }
    }
}
