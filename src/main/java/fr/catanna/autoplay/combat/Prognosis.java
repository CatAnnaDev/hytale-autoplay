package fr.catanna.autoplay.combat;

import com.hypixel.hytale.server.core.entity.ItemUtils;
import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageCause;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageSystems.ArmorDamageReduction;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageSystems.ArmorDamageReduction.ArmorResistanceModifiers;
import fr.catanna.autoplay.world.Condition;
import fr.catanna.autoplay.world.Self;
import java.util.Map;

final class Prognosis {
    private Prognosis() {}

    static double tide(Self self, double seconds, double ceiling) {
        Condition condition = Condition.of(self);
        if (condition.spells().isEmpty()) {
            return 0;
        }
        InventoryComponent.Armor worn =
            self.commands().getComponent(self.ref(), InventoryComponent.Armor.getComponentType());
        Map<DamageCause, ArmorResistanceModifiers> shields = worn == null ? Map.of()
            : ArmorDamageReduction.getResistanceModifiers(self.world(), worn.getInventory(),
                ItemUtils.canApplyItemStackPenalties(self.ref(), self.commands()),
                self.commands().getComponent(self.ref(), EffectControllerComponent.getComponentType()));
        return condition.tide(seconds, ceiling, cause -> passed(shields, cause));
    }

    private static double passed(Map<DamageCause, ArmorResistanceModifiers> shields, String cause) {
        DamageCause known = DamageCause.getAssetMap().getAsset(cause);
        return known == null ? 1 : Plating.passed(shields, known);
    }
}
