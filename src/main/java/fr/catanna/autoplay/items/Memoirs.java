package fr.catanna.autoplay.items;

import com.hypixel.hytale.builtin.adventure.memories.MemoriesPlugin;
import com.hypixel.hytale.builtin.adventure.memories.component.PlayerMemories;
import com.hypixel.hytale.builtin.adventure.memories.page.MemoriesPage;
import com.hypixel.hytale.protocol.BlockPosition;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.protocol.packets.interface_.Page;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.InteractionManager;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.pages.PageManager;
import com.hypixel.hytale.server.core.modules.interaction.InteractionModule;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction;
import fr.catanna.autoplay.world.Self;
import java.util.List;
import org.joml.Vector3i;

public final class Memoirs {
    private static final double DETOUR = 120;
    private static final int HANDFUL = 12;
    private static final List<Integer> LEVELS = List.of(10, 25, 50, 100, 200);

    private Memoirs() {}

    public static boolean awakened(Self self) {
        PlayerMemories memories = memories(self);
        return memories != null && memories.getMemoriesCapacity() > 0;
    }

    public static int carried(Self self) {
        PlayerMemories memories = memories(self);
        return memories == null ? 0 : memories.getRecordedMemories().size();
    }

    public static int recorded() {
        return MemoriesPlugin.get().getRecordedMemories().size();
    }

    public static int level(Self self) {
        return MemoriesPlugin.get().getMemoriesLevel(self.world().getGameplayConfig());
    }

    public static boolean due(Self self) {
        return due(awakened(self) ? memories(self).getMemoriesCapacity() : 0, carried(self));
    }

    public static boolean worthwhile(Self self, double distance) {
        return awakened(self) && worthwhile(carried(self), recorded(), distance);
    }

    static boolean worthwhile(int carried, int recorded, double distance) {
        return distance <= DETOUR && carried > 0 && (carried >= HANDFUL
            || LEVELS.stream().anyMatch(level -> recorded < level && recorded + carried >= level));
    }

    static boolean due(int capacity, int carried) {
        return carried >= capacity;
    }

    public static boolean touch(Self self, Vector3i heart, BlockType block) {
        String action = block.getInteractions().get(InteractionType.Use);
        InteractionManager manager = self.commands().getComponent(
            self.ref(), InteractionModule.get().getInteractionManagerComponent());
        if (action == null || manager == null) {
            return false;
        }
        InteractionContext context =
            InteractionContext.forInteraction(manager, self.ref(), InteractionType.Use, self.commands());
        BlockPosition target = new BlockPosition(heart.x, heart.y, heart.z);
        context.getMetaStore().putMetaObject(Interaction.TARGET_BLOCK, target);
        context.getMetaStore().putMetaObject(Interaction.TARGET_BLOCK_RAW, target);
        return manager.tryStartChain(self.ref(), self.commands(), InteractionType.Use, context,
            RootInteraction.getRootInteractionOrUnknown(action));
    }

    public static void record(Self self) {
        if (pages(self).getCustomPage() instanceof MemoriesPage page) {
            MemoriesPage.PageEventData click = new MemoriesPage.PageEventData();
            click.action = MemoriesPage.PageAction.Record;
            self.commands().run(store -> page.handleDataEvent(self.ref(), store, click));
        }
    }

    public static void close(Self self) {
        PageManager pages = pages(self);
        self.commands().run(store -> pages.setPage(self.ref(), store, Page.None));
    }

    private static PageManager pages(Self self) {
        return self.commands().getComponent(self.ref(), Player.getComponentType()).getPageManager();
    }

    private static PlayerMemories memories(Self self) {
        return self.commands().getComponent(self.ref(), PlayerMemories.getComponentType());
    }
}
