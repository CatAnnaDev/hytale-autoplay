package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.asset.type.entityeffect.config.EntityEffect;
import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.none.simple.ApplyEffectInteraction;
import fr.catanna.autoplay.world.Self;

final class Nutrition {
    private static final int BEST_TIER = 3;
    private static final String EFFECT = "Effect";
    private static final String HEALING = "Heal";
    private static final String CHECK = "_TierCheck_T";
    private static final String BUFF = "_Buff_T";

    private Nutrition() {}

    static Dish dish(ItemStack stack) {
        Dish dish = Dish.NONE;
        for (String id : interactions(stack)) {
            String buff = buff(id);
            dish = buff == null ? dish : dish.with(buff);
        }
        return dish;
    }

    static Dish active(EffectControllerComponent effects) {
        Dish active = Dish.NONE;
        for (int tier = 1; tier <= BEST_TIER; tier++) {
            for (String buff : Dish.buffs(tier)) {
                EntityEffect effect = effect(buff);
                active = effect != null && effects.hasEffect(effect) ? active.with(buff) : active;
            }
        }
        return active;
    }

    static boolean edible(ItemStack stack, EffectControllerComponent effects) {
        EntityEffect healing = healing(stack);
        return healing != null && !effects.hasEffect(healing);
    }

    static void digest(Self self, ItemStack stack, EffectControllerComponent effects) {
        effects.addEffect(self.ref(), healing(stack), self.commands());
        for (String id : interactions(stack)) {
            String buff = buff(id);
            if (buff != null && !outclassed(buff, effects)) {
                supersede(self, buff, effects);
                effects.addEffect(self.ref(), effect(buff), self.commands());
            }
        }
    }

    static String buff(String interaction) {
        int check = interaction.indexOf(CHECK);
        return check < 0 ? null : interaction.substring(0, check) + BUFF + interaction.substring(check + CHECK.length());
    }

    private static boolean outclassed(String buff, EffectControllerComponent effects) {
        String family = buff.substring(0, buff.length() - 1);
        for (int tier = tier(buff) + 1; tier <= BEST_TIER; tier++) {
            EntityEffect better = effect(family + tier);
            if (better != null && effects.hasEffect(better)) {
                return true;
            }
        }
        return false;
    }

    private static void supersede(Self self, String buff, EffectControllerComponent effects) {
        String family = buff.substring(0, buff.length() - 1);
        for (int tier = 1; tier < tier(buff); tier++) {
            int lesser = EntityEffect.getAssetMap().getIndex(family + tier);
            if (effects.hasEffect(lesser)) {
                effects.removeEffect(self.ref(), lesser, self.commands());
            }
        }
    }

    private static int tier(String buff) {
        return buff.charAt(buff.length() - 1) - '0';
    }

    private static EntityEffect effect(String id) {
        return EntityEffect.getAssetMap().getAsset(id);
    }

    private static EntityEffect healing(ItemStack stack) {
        if (ItemStack.isEmpty(stack) || !stack.getItem().isConsumable()) {
            return null;
        }
        for (String id : interactions(stack)) {
            if (Interaction.getAssetMap().getAsset(id) instanceof ApplyEffectInteraction apply
                && apply.getEffectId().contains(HEALING)) {
                return effect(apply.getEffectId());
            }
        }
        return null;
    }

    private static String[] interactions(ItemStack stack) {
        String root = stack.getItem().getInteractionVars().get(EFFECT);
        return root == null ? new String[0] : RootInteraction.getRootInteractionOrUnknown(root).getInteractionIds();
    }
}
