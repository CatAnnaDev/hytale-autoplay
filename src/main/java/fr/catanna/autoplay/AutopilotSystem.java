package fr.catanna.autoplay;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.tick.EntityTickingSystem;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.movement.MovementManager;
import com.hypixel.hytale.server.core.entity.movement.MovementStatesComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.Damage;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.modules.physics.component.Velocity;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.combat.Ward;
import fr.catanna.autoplay.world.Self;
import java.util.logging.Level;
import org.joml.Vector3dc;

final class AutopilotSystem extends EntityTickingSystem<EntityStore> {
    private final ComponentType<EntityStore, Autopilot> type;
    private final HytaleLogger logger;
    private final Recorder recorder;
    private final Query<EntityStore> query;

    AutopilotSystem(ComponentType<EntityStore, Autopilot> type, HytaleLogger logger, Recorder recorder) {
        this.recorder = recorder;
        this.type = type;
        this.logger = logger;
        query = Query.and(type, Player.getComponentType(), PlayerRef.getComponentType(), TransformComponent.getComponentType(),
            Velocity.getComponentType(), MovementManager.getComponentType(), MovementStatesComponent.getComponentType());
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
        Autopilot autopilot = chunk.getComponent(index, type);
        if (chunk.getComponent(index, Player.getComponentType()).isWaitingForClientReady()) {
            autopilot.halt();
            return;
        }
        PlayerRef player = chunk.getComponent(index, PlayerRef.getComponentType());
        Vector3dc position = autopilot.locate(
            chunk.getComponent(index, TransformComponent.getComponentType()).getPosition(),
            chunk.getComponent(index, Velocity.getComponentType()).getClientVelocity(),
            !player.getTeleportAckTracker().isEmpty(),
            chunk.getComponent(index, MovementStatesComponent.getComponentType()).getMovementStates().onGround, delta);
        Self self = new Self(chunk.getReferenceTo(index), commands, store.getExternalData().getWorld(),
            player, position,
            chunk.getComponent(index, MovementStatesComponent.getComponentType()).getMovementStates());
        DeathComponent death = chunk.getComponent(index, DeathComponent.getComponentType());
        if (death == null) {
            live(delta, self, autopilot);
        } else if (autopilot.die(self, robbed(death))) {
            report(death, self.position());
        } else if (autopilot.wantsRespawn(delta)) {
            commands.run(world -> DeathComponent.respawn(world, self.ref()));
        }
    }

    private static boolean robbed(DeathComponent death) {
        return death.getItemsLostOnDeath() != null && death.getItemsLostOnDeath().length > 0;
    }

    private void live(float delta, Self self, Autopilot autopilot) {
        try {
            if (Ward.release(self)) {
                logger.at(Level.INFO).log("Autoplay drops a stuck invulnerability");
            }
            long start = System.nanoTime();
            autopilot.live(delta, self, logger);
            recorder.note(self, self.commands().getComponent(self.ref(), Velocity.getComponentType()).getClientVelocity(),
                autopilot.mode(), System.nanoTime() - start);
        } catch (RuntimeException failure) {
            logger.at(Level.SEVERE).withCause(failure).log("Autoplay stopped itself after an error");
            autopilot.halt();
            self.commands().removeComponent(self.ref(), type);
            self.player().sendMessage(Message.raw("Autoplay : arrete apres une erreur, voir les logs"));
        }
    }

    private void report(DeathComponent death, Vector3dc position) {
        Damage damage = death.getDeathInfo();
        logger.at(Level.INFO).log("Autoplay death at %.1f %.1f %.1f, cause %s, source %s, amount %s",
            position.x(), position.y(), position.z(),
            death.getDeathCause() == null ? "unknown" : death.getDeathCause().getId(),
            damage == null ? "unknown" : damage.getSource().getClass().getSimpleName(),
            damage == null ? "unknown" : damage.getAmount());
    }
}
