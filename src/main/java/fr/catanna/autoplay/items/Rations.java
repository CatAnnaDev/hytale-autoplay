package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.none.simple.ApplyEffectInteraction;

final class Rations {
    private static final String EFFECT = "Effect";
    private static final String HEALING = "Heal";

    private Rations() {}

    static boolean heals(ItemStack stack) {
        String root = ItemStack.isEmpty(stack) || !stack.getItem().isConsumable()
            || stack.getItem().getInteractionVars() == null ? null : stack.getItem().getInteractionVars().get(EFFECT);
        if (root == null) {
            return false;
        }
        for (String id : RootInteraction.getRootInteractionOrUnknown(root).getInteractionIds()) {
            if (Interaction.getAssetMap().getAsset(id) instanceof ApplyEffectInteraction apply
                && apply.getEffectId().contains(HEALING)) {
                return true;
            }
        }
        return false;
    }
}
