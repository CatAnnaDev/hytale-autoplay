package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.asset.type.item.config.ItemArmor;
import com.hypixel.hytale.server.core.asset.type.item.config.ItemToolSpec;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageCause;
import com.hypixel.hytale.server.core.modules.entity.damage.ResistanceModifier;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import com.hypixel.hytale.server.core.modules.entitystats.modifier.StaticModifier;
import fr.catanna.autoplay.world.Self;

final class Gear {
    private static final double BASE_HEALTH = 100;
    private static final double TOLERANCE = 1e-6;
    private static final double LEVEL_EDGE = 1e-4;

    private Gear() {}

    static boolean improves(Self self, ItemStack stack) {
        return !ItemStack.isEmpty(stack) && Satchel.sound(stack)
            && (stack.getItem().getArmor() != null || stack.getItem().getTool() != null
                || Style.of(stack.getItemId()) != Style.FISTS || Launcher.fits(stack.getItemId()))
            && !Satchel.equipped(self, stack.getItemId());
    }

    static boolean rivals(Item owned, String wanted) {
        if (owned.getId().equals(wanted)) {
            return true;
        }
        Item goal = Item.getAssetMap().getAsset(wanted);
        if (goal == null) {
            return false;
        }
        if (goal.getArmor() != null) {
            return owned.getArmor() != null && owned.getArmor().getArmorSlot() == goal.getArmor().getArmorSlot()
                && protection(owned) >= protection(goal) - TOLERANCE;
        }
        if (Style.of(wanted) != Style.FISTS) {
            return Style.of(owned.getId()) != Style.FISTS
                && Blades.rank(owned) >= Blades.rank(goal) - TOLERANCE;
        }
        if (wanted.startsWith(Quiver.BOW)) {
            return owned.getId().startsWith(Quiver.BOW) && Goals.tier(owned.getId()) >= Goals.tier(wanted);
        }
        if (wanted.startsWith(Launcher.CROSSBOW)) {
            return owned.getId().startsWith(Launcher.CROSSBOW) && Launcher.of(owned).hit() >= Launcher.of(goal).hit();
        }
        if (!family(owned.getId()).equals(family(wanted))) {
            return false;
        }
        return goal.getTool() != null && owned.getTool() != null
            && covers(owned.getTool().getSpecs(), goal.getTool().getSpecs());
    }

    static double ranked(double power, int level) {
        return power + level * LEVEL_EDGE;
    }

    static double protection(Item item) {
        return ranked(protection(item.getArmor()), item.getItemLevel());
    }

    private static double protection(ItemArmor armor) {
        double health = 0;
        StaticModifier[] boosts = armor.getStatModifiers() == null
            ? null : armor.getStatModifiers().get(DefaultEntityStatTypes.getHealth());
        for (int index = 0; boosts != null && index < boosts.length; index++) {
            health += boosts[index].getAmount();
        }
        double absorbed = 0;
        ResistanceModifier[] shields = armor.getDamageResistanceValues() == null
            ? null : armor.getDamageResistanceValues().get(DamageCause.PHYSICAL);
        for (int index = 0; shields != null && index < shields.length; index++) {
            absorbed += shields[index].getAmount();
        }
        return endurance(health, absorbed);
    }

    static double endurance(double health, double absorbed) {
        return (BASE_HEALTH + health) / (1 - Math.clamp(absorbed, 0, 0.99));
    }

    static boolean covers(ItemToolSpec[] owned, ItemToolSpec[] wanted) {
        if (owned == null || wanted == null || wanted.length == 0) {
            return false;
        }
        for (ItemToolSpec need : wanted) {
            if (!need.isIncorrect() && !covers(owned, need)) {
                return false;
            }
        }
        return true;
    }

    static String family(String item) {
        return item.substring(0, item.lastIndexOf('_') + 1);
    }

    private static boolean covers(ItemToolSpec[] owned, ItemToolSpec need) {
        for (ItemToolSpec spec : owned) {
            if (spec.getGatherType().equals(need.getGatherType()) && !spec.isIncorrect()
                && spec.getPower() >= need.getPower() - TOLERANCE && spec.getQuality() >= need.getQuality()) {
                return true;
            }
        }
        return false;
    }
}
