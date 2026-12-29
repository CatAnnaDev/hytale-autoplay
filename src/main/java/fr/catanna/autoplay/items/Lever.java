package fr.catanna.autoplay.items;

import com.hypixel.hytale.protocol.BlockPosition;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.InteractionManager;
import com.hypixel.hytale.server.core.event.events.ecs.UseBlockEvent;
import com.hypixel.hytale.server.core.modules.interaction.InteractionModule;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction;
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import fr.catanna.autoplay.world.Self;
import org.joml.Vector3i;

public final class Lever {
    private Lever() {}

    public static boolean idle(SectionReader blocks, Vector3i place) {
        BlockType block = block(blocks, place);
        return block != null && block.getInteractions().get(InteractionType.Use) != null;
    }

    public static boolean pull(Self self, SectionReader blocks, Vector3i place) {
        BlockType block = block(blocks, place);
        String action = block == null ? null : block.getInteractions().get(InteractionType.Use);
        InteractionManager manager = self.commands().getComponent(
            self.ref(), InteractionModule.get().getInteractionManagerComponent());
        if (action == null || manager == null) {
            return false;
        }
        InteractionContext context =
            InteractionContext.forInteraction(manager, self.ref(), InteractionType.Use, self.commands());
        BlockPosition target = new BlockPosition(place.x, place.y, place.z);
        context.getMetaStore().putMetaObject(Interaction.TARGET_BLOCK, target);
        context.getMetaStore().putMetaObject(Interaction.TARGET_BLOCK_RAW, target);
        ChunkStore chunks = self.world().getChunkStore();
        UseBlockEvent.Pre asked = new UseBlockEvent.Pre(chunks, InteractionType.Use, context, place, block);
        self.commands().invoke(self.ref(), asked);
        if (asked.isCancelled() || !manager.tryStartChain(self.ref(), self.commands(), InteractionType.Use, context,
            RootInteraction.getRootInteractionOrUnknown(action))) {
            return false;
        }
        self.commands().invoke(self.ref(), new UseBlockEvent.Post(chunks, InteractionType.Use, context, place, block));
        return true;
    }

    private static BlockType block(SectionReader blocks, Vector3i place) {
        return BlockType.getAssetMap().getAsset(blocks.getBlock(place.x, place.y, place.z));
    }
}
