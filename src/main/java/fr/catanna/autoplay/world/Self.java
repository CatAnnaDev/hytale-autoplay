package fr.catanna.autoplay.world;

import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.protocol.MovementStates;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3dc;

public record Self(Ref<EntityStore> ref, CommandBuffer<EntityStore> commands, World world, PlayerRef player,
            Vector3dc position, MovementStates states) {
    public static final double EYE_HEIGHT = 1.6;

    public boolean settled() {
        return states.onGround || states.inFluid;
    }
}
