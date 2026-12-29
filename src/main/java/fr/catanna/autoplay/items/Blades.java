package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.server.DamageEntityInteraction;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class Blades {
    private static final float[] BARE = {1};
    private static final Map<String, float[]> KNOWN =
        new ConcurrentHashMap<>(Map.of("Tool_Hatchet_Crude", new float[] {5}));

    private Blades() {}

    public static float[] swings(ItemStack stack) {
        return ItemStack.isEmpty(stack) || stack.isBroken() ? BARE : swings(stack.getItem());
    }

    public static double strength(ItemStack stack) {
        return strength(swings(stack), Style.of(stack));
    }

    static double rank(ItemStack stack) {
        return ItemStack.isEmpty(stack) ? strength(stack)
            : Gear.ranked(strength(stack), stack.getItem().getItemLevel());
    }

    static double rank(Item item) {
        return Gear.ranked(strength(item), item.getItemLevel());
    }

    private static double strength(Item item) {
        return strength(swings(item), Style.of(item.getId()));
    }

    static double strength(float[] hits, Style style) {
        double total = 0;
        for (float hit : hits) {
            total += hit;
        }
        return total / style.seconds();
    }

    private static float[] swings(Item item) {
        return KNOWN.computeIfAbsent(item.getId(), id -> {
            Style style = Style.of(id);
            return style == Style.FISTS ? BARE : read(item, style);
        });
    }

    private static float[] read(Item item, Style style) {
        float[] hits = new float[style.blows().size()];
        for (int swing = 0; swing < hits.length; swing++) {
            String blow = style.blows().get(swing);
            hits[swing] = hit(item, blow, style.standard(blow));
        }
        return hits;
    }

    static float hit(Item item, String blow, String standard) {
        String root = item.getInteractionVars() == null ? null : item.getInteractionVars().get(blow);
        return root == null ? damage(standard)
            : damage(RootInteraction.getRootInteractionOrUnknown(root).getInteractionIds());
    }

    private static float damage(String... interactions) {
        float total = 0;
        for (String id : interactions) {
            Interaction interaction = Interaction.getInteractionOrUnknown(id);
            if (interaction instanceof DamageEntityInteraction blow && blow.getDamageCalculator() != null
                && blow.getDamageCalculator().getBaseDamage() != null) {
                for (float amount : blow.getDamageCalculator().getBaseDamage().values()) {
                    total += amount;
                }
            }
        }
        return total;
    }
}
