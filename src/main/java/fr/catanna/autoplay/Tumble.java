package fr.catanna.autoplay;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.SystemGroup;
import com.hypixel.hytale.component.dependency.Dependency;
import com.hypixel.hytale.component.dependency.Order;
import com.hypixel.hytale.component.dependency.SystemDependency;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.tick.EntityTickingSystem;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.movement.MovementConfig;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageModule;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageSystems;
import com.hypixel.hytale.server.core.modules.entity.player.PlayerInput;
import com.hypixel.hytale.server.core.modules.physics.component.Velocity;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.Set;
import java.util.logging.Level;

final class Tumble extends EntityTickingSystem<EntityStore> {
    private final HytaleLogger logger;
    private final Query<EntityStore> query;
    private final Set<Dependency<EntityStore>> order =
        Set.of(new SystemDependency<>(Order.BEFORE, DamageSystems.FallDamagePlayers.class));

    Tumble(ComponentType<EntityStore, Autopilot> type, HytaleLogger logger) {
        this.logger = logger;
        query = Query.and(type, Player.getComponentType(), PlayerInput.getComponentType(), Velocity.getComponentType());
    }

    @Override
    public Query<EntityStore> getQuery() {
        return query;
    }

    @Override
    public SystemGroup<EntityStore> getGroup() {
        return DamageModule.get().getGatherDamageGroup();
    }

    @Override
    public Set<Dependency<EntityStore>> getDependencies() {
        return order;
    }

    @Override
    public boolean isParallel(int first, int second) {
        return false;
    }

    @Override
    public void tick(float delta, int index, ArchetypeChunk<EntityStore> chunk, Store<EntityStore> store,
                     CommandBuffer<EntityStore> commands) {
        if (chunk.getComponent(index, Player.getComponentType()).getCurrentFallDistance() <= 0) {
            return;
        }
        int rules = store.getExternalData().getWorld().getGameplayConfig().getPlayerConfig().getMovementConfigIndex();
        MovementConfig limits = MovementConfig.getAssetMap().getAsset(rules);
        double fall = Math.abs(chunk.getComponent(index, Velocity.getComponentType()).getClientVelocity().y);
        for (PlayerInput.InputUpdate update
            : chunk.getComponent(index, PlayerInput.getComponentType()).getMovementUpdateQueue()) {
            if (update instanceof PlayerInput.SetClientVelocity moved) {
                fall = Math.abs(moved.getVelocity().y);
            } else if (update instanceof PlayerInput.SetMovementStates states && states.movementStates().onGround) {
                if (rolls(fall, limits.getMinFallSpeedToEngageRoll(), limits.getMaxFallSpeedToEngageRoll())) {
                    states.movementStates().rolling = true;
                    logger.at(Level.INFO).log("Autoplay rolls out of a fall at %.1f", fall);
                }
                return;
            }
        }
    }

    static boolean rolls(double fall, double slowest, double fastest) {
        return fall > slowest && fall <= fastest;
    }
}
