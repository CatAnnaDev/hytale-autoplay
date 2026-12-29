package fr.catanna.autoplay;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.SystemGroup;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.modules.entity.damage.Damage;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageEventSystem;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageModule;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.components.NPCComponent;
import fr.catanna.autoplay.world.Tally;
import java.util.logging.Level;

final class Wounds extends DamageEventSystem {
    private final ComponentType<EntityStore, Autopilot> bot;
    private final HytaleLogger logger;
    private final Tally tally;

    Wounds(ComponentType<EntityStore, Autopilot> bot, HytaleLogger logger, Tally tally) {
        this.tally = tally;
        this.bot = bot;
        this.logger = logger;
    }

    @Override
    public Query<EntityStore> getQuery() {
        return bot;
    }

    @Override
    public SystemGroup<EntityStore> getGroup() {
        return DamageModule.get().getInspectDamageGroup();
    }

    @Override
    public void handle(int index, ArchetypeChunk<EntityStore> chunk, Store<EntityStore> store,
                       CommandBuffer<EntityStore> commands, Damage damage) {
        if (!damage.isCancelled() && damage.getAmount() > 0) {
            tally.add(Tally.Count.DAMAGE_TAKEN, damage.getAmount());
            logger.at(Level.INFO).log("Autoplay wounded: %.1f of %.1f by %s from %s", damage.getAmount(),
                damage.getInitialAmount(), damage.getCause() == null ? "unknown" : damage.getCause().getId(),
                culprit(store, damage.getSource()));
        }
    }

    private static String culprit(Store<EntityStore> store, Damage.Source source) {
        NPCComponent creature = source instanceof Damage.EntitySource entity && entity.getRef() != null
            && entity.getRef().isValid() ? store.getComponent(entity.getRef(), NPCComponent.getComponentType()) : null;
        return creature == null ? source.getClass().getSimpleName() : creature.getRoleName();
    }
}
