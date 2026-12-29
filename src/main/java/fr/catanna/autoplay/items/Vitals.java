package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatValue;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import fr.catanna.autoplay.world.Self;

record Vitals(double health, double ceiling, double stamina, double energy, Ailments ailments) {
    static Vitals of(Self self) {
        EntityStatMap stats = self.commands().getComponent(self.ref(), EntityStatMap.getComponentType());
        EntityStatValue health = stats.get(DefaultEntityStatTypes.getHealth());
        return new Vitals(health.get(), health.getMax(), share(stats.get(DefaultEntityStatTypes.getStamina())),
            share(stats.get(DefaultEntityStatTypes.getSignatureEnergy())), Ailments.of(self));
    }

    double vigor() {
        return health / Math.max(1, ceiling);
    }

    private static double share(EntityStatValue stat) {
        return stat == null || stat.getMax() <= 0 ? 1 : Math.max(0, stat.get()) / stat.getMax();
    }
}
