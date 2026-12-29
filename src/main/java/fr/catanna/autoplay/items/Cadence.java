package fr.catanna.autoplay.items;

import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.InteractionManager;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.interaction.InteractionModule;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.client.ChainingInteraction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.data.Collector;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.data.CollectorTag;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.none.ParallelInteraction;
import fr.catanna.autoplay.world.Self;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class Cadence implements Collector {
    static final float USUAL_SECONDS = 0.35f;
    private static final Map<String, Float> KNOWN = new ConcurrentHashMap<>();

    private final Tempo tempo = new Tempo();
    private int swings;

    private Cadence() {}

    public static float seconds(Self self, ItemStack tool) {
        if (ItemStack.isEmpty(tool) || tool.getItem().getTool() == null) {
            return USUAL_SECONDS;
        }
        return KNOWN.computeIfAbsent(tool.getItemId(), id -> measure(self, tool.getItem()));
    }

    private static float measure(Self self, Item item) {
        String name = item.getInteractions().get(InteractionType.Primary);
        RootInteraction root = name == null ? null : RootInteraction.getAssetMap().getAsset(name);
        InteractionManager manager = self.commands().getComponent(
            self.ref(), InteractionModule.get().getInteractionManagerComponent());
        if (root == null || manager == null) {
            return USUAL_SECONDS;
        }
        InteractionContext context =
            InteractionContext.forInteraction(manager, self.ref(), InteractionType.Primary, self.commands());
        context.setInteractionVarsGetter(ignored -> item.getInteractionVars());
        Cadence walk = new Cadence();
        InteractionManager.walkChain(walk, InteractionType.Primary, context, root);
        return rhythm(root.getCooldown() == null ? USUAL_SECONDS : root.getCooldown().cooldown,
            walk.tempo.seconds(), walk.swings);
    }

    static float rhythm(float cooldown, double chain, int swings) {
        return (float) Math.max(cooldown, chain / Math.max(1, swings));
    }

    @Override
    public boolean collect(CollectorTag tag, InteractionContext context, Interaction interaction) {
        tempo.branch(tag);
        swings += tag instanceof ChainingInteraction.ChainingTag ? 1 : 0;
        tempo.pass(interaction.getRunTime());
        return false;
    }

    @Override
    public void into(InteractionContext context, Interaction interaction) {
        tempo.enter(interaction instanceof ParallelInteraction, 0);
    }

    @Override
    public void outof() {
        tempo.leave();
    }

    @Override
    public void start() {}

    @Override
    public void finished() {}
}
