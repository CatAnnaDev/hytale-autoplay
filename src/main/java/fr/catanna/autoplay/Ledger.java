package fr.catanna.autoplay;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.CancellableEcsEvent;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.event.events.ecs.BreakBlockEvent;
import com.hypixel.hytale.server.core.event.events.ecs.CraftRecipeEvent;
import com.hypixel.hytale.server.core.event.events.ecs.PlaceBlockEvent;
import com.hypixel.hytale.server.core.modules.entity.damage.event.KillFeedEvent;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.components.NPCComponent;
import fr.catanna.autoplay.world.Tally;
import java.util.logging.Level;

abstract class Ledger<E extends CancellableEcsEvent> extends EntityEventSystem<EntityStore, E> {
    private final ComponentType<EntityStore, Autopilot> bot;
    private final Tally tally;
    private final Tally.Count count;

    Ledger(Class<E> event, ComponentType<EntityStore, Autopilot> bot, Tally tally, Tally.Count count) {
        super(event);
        this.bot = bot;
        this.tally = tally;
        this.count = count;
    }

    @Override
    public Query<EntityStore> getQuery() {
        return bot;
    }

    @Override
    public void handle(int index, ArchetypeChunk<EntityStore> chunk, Store<EntityStore> store,
                       CommandBuffer<EntityStore> commands, E event) {
        if (!event.isCancelled()) {
            tally.add(count, 1);
        }
    }

    static final class Broken extends Ledger<BreakBlockEvent> {
        Broken(ComponentType<EntityStore, Autopilot> bot, Tally tally) {
            super(BreakBlockEvent.class, bot, tally, Tally.Count.BLOCKS_BROKEN);
        }
    }

    static final class Placed extends Ledger<PlaceBlockEvent> {
        Placed(ComponentType<EntityStore, Autopilot> bot, Tally tally) {
            super(PlaceBlockEvent.class, bot, tally, Tally.Count.BLOCKS_PLACED);
        }
    }

    static final class Crafted extends Ledger<CraftRecipeEvent.Post> {
        Crafted(ComponentType<EntityStore, Autopilot> bot, Tally tally) {
            super(CraftRecipeEvent.Post.class, bot, tally, Tally.Count.CRAFTS);
        }
    }

    static final class Killed extends Ledger<KillFeedEvent.KillerMessage> {
        private final HytaleLogger logger;

        Killed(ComponentType<EntityStore, Autopilot> bot, Tally tally, HytaleLogger logger) {
            super(KillFeedEvent.KillerMessage.class, bot, tally, Tally.Count.KILLS);
            this.logger = logger;
        }

        @Override
        public void handle(int index, ArchetypeChunk<EntityStore> chunk, Store<EntityStore> store,
                           CommandBuffer<EntityStore> commands, KillFeedEvent.KillerMessage event) {
            super.handle(index, chunk, store, commands, event);
            NPCComponent creature = store.getComponent(event.getTargetRef(), NPCComponent.getComponentType());
            logger.at(Level.INFO).log("Autoplay slew %s", creature == null ? "someone" : creature.getRoleName());
        }
    }
}
