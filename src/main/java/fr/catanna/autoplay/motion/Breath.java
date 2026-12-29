package fr.catanna.autoplay.motion;

import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatValue;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;

public final class Breath {
    private Breath() {}

    public static double left(EntityStatMap stats) {
        EntityStatValue stamina = stats == null ? null : stats.get(DefaultEntityStatTypes.getStamina());
        return stamina == null ? 0 : stamina.get();
    }
}
