package fr.catanna.autoplay.world;

import com.hypixel.hytale.server.core.universe.world.World;
import java.util.Locale;

public enum Dimension {
    ORBIS, TEMPLE, BREACH, DEEPWORKS, FRAGMENT;

    public static Dimension of(World world) {
        return of(world.getName());
    }

    public static Dimension of(String name) {
        String known = name.toLowerCase(Locale.ROOT).replace('-', '_');
        if (known.contains("forgotten_temple")) {
            return TEMPLE;
        }
        if (known.contains("the_deepworks")) {
            return DEEPWORKS;
        }
        if (known.contains("portals_goblins")) {
            return BREACH;
        }
        return known.contains("instance_portals_") ? FRAGMENT : ORBIS;
    }

    public boolean foreign() {
        return this != ORBIS;
    }

    public boolean sealed() {
        return this == TEMPLE || this == DEEPWORKS;
    }

    public boolean robs() {
        return this == ORBIS || this == BREACH;
    }
}
