package fr.catanna.autoplay.world;

import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.entityeffect.config.EntityEffect;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.InteractionManager;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.data.Collector;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.data.CollectorTag;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.none.simple.ApplyEffectInteraction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.server.DamageEntityInteraction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.server.combat.DamageCalculator;
import java.util.List;

public final class Hazards {
    private static final class Probe implements Collector {
        private boolean hurts;

        @Override
        public void start() {}

        @Override
        public void into(InteractionContext context, Interaction interaction) {}

        @Override
        public boolean collect(CollectorTag tag, InteractionContext context, Interaction interaction) {
            hurts |= interaction instanceof DamageEntityInteraction blow && harms(blow.getDamageCalculator())
                || interaction instanceof ApplyEffectInteraction curse && harms(curse.getEffectId());
            return hurts;
        }

        @Override
        public void outof() {}

        @Override
        public void finished() {}
    }

    private Hazards() {}

    public static boolean hurts(BlockType block) {
        if (block.getDamageToEntities() > 0) {
            return true;
        }
        String root = block.getInteractions() == null ? null : block.getInteractions().get(InteractionType.Collision);
        if (root == null) {
            return false;
        }
        if (block.getExplosionConfig() != null) {
            return true;
        }
        Probe probe = new Probe();
        InteractionManager.walkInteractions(probe, null, CollectorTag.ROOT,
            RootInteraction.getRootInteractionOrUnknown(root).getInteractionIds());
        return probe.hurts;
    }

    public static List<String> known() {
        return BlockType.getAssetMap().getAssetMap().values().stream().filter(Hazards::hurts).map(BlockType::getId)
            .sorted().toList();
    }

    private static boolean harms(String effect) {
        EntityEffect known = effect == null ? null : EntityEffect.getAssetMap().getAsset(effect);
        return known != null && harms(known.getDamageCalculator());
    }

    private static boolean harms(DamageCalculator damage) {
        if (damage != null && damage.getBaseDamage() != null) {
            for (float amount : damage.getBaseDamage().values()) {
                if (amount > 0) {
                    return true;
                }
            }
        }
        return false;
    }
}
