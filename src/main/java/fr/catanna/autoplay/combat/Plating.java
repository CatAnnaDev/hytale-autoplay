package fr.catanna.autoplay.combat;

import com.hypixel.hytale.server.core.entity.ItemUtils;
import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageCause;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageSystems.ArmorDamageReduction;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageSystems.ArmorDamageReduction.ArmorResistanceModifiers;
import fr.catanna.autoplay.world.Self;
import java.util.Map;

final class Plating {
    private static final long FRESH_NANOS = 500_000_000L;
    private static final double SAMPLE = 100;

    private long readAt = System.nanoTime() - FRESH_NANOS;
    private double physical = 1;
    private double projectile = 1;

    Bite soften(Self self, Bite raw) {
        long now = System.nanoTime();
        if (now - readAt >= FRESH_NANOS) {
            readAt = now;
            read(self);
        }
        return raw.through(physical, projectile);
    }

    private void read(Self self) {
        InventoryComponent.Armor worn =
            self.commands().getComponent(self.ref(), InventoryComponent.Armor.getComponentType());
        if (worn == null) {
            physical = 1;
            projectile = 1;
            return;
        }
        Map<DamageCause, ArmorResistanceModifiers> shields = ArmorDamageReduction.getResistanceModifiers(self.world(),
            worn.getInventory(), ItemUtils.canApplyItemStackPenalties(self.ref(), self.commands()),
            self.commands().getComponent(self.ref(), EffectControllerComponent.getComponentType()));
        physical = passed(shields, DamageCause.PHYSICAL);
        projectile = passed(shields, DamageCause.PROJECTILE);
    }

    static double passed(Map<DamageCause, ArmorResistanceModifiers> shields, DamageCause cause) {
        double left = SAMPLE;
        ArmorResistanceModifiers shield = shields.get(cause);
        while (shield != null) {
            left = Math.max(0, left - shield.flatModifier) * Math.max(0, 1 - shield.multiplierModifier);
            shield = shield.inheritedParentId == null ? null : shields.get(shield.inheritedParentId);
        }
        return left / SAMPLE;
    }
}
