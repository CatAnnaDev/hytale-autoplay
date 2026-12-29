package fr.catanna.autoplay.world;

import com.hypixel.hytale.server.spawning.assets.spawns.config.RoleSpawnParameters;
import com.hypixel.hytale.server.spawning.assets.spawns.config.WorldNPCSpawn;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

public final class Rhythm {
    private static final double HOURS = 24;
    private static final double STEP = 0.25;

    private final Map<String, Double> shares = new HashMap<>();

    public static Rhythm scan(double dusk, double dawn) {
        Rhythm rhythm = new Rhythm();
        for (WorldNPCSpawn spawn : WorldNPCSpawn.getAssetMap().getAssetMap().values()) {
            double[] range = spawn.getDayTimeRange();
            double share = range == null ? 1 : share(range[0], range[1], dusk, dawn);
            for (RoleSpawnParameters creature : spawn.getNPCs()) {
                rhythm.learn(creature.getId(), share);
            }
        }
        return rhythm;
    }

    void learn(String role, double share) {
        shares.merge(role, share, Math::max);
    }

    public double abroad(Collection<String> roles, Collection<String> local) {
        double near = -1;
        double anywhere = -1;
        for (String role : roles) {
            Double share = shares.get(role);
            if (share == null) {
                continue;
            }
            anywhere = Math.max(anywhere, share);
            if (local.contains(role)) {
                near = Math.max(near, share);
            }
        }
        return near >= 0 ? near : anywhere >= 0 ? anywhere : 1;
    }

    static double share(double from, double to, double dusk, double dawn) {
        double night = (dawn - dusk + HOURS) % HOURS;
        int steps = (int) Math.round(night / STEP);
        int awake = 0;
        for (int step = 0; step < steps; step++) {
            double hour = (dusk + (step + 0.5) * STEP) % HOURS;
            awake += from <= to ? from <= hour && hour <= to ? 1 : 0 : hour >= from || hour <= to ? 1 : 0;
        }
        return steps == 0 ? 1 : (double) awake / steps;
    }
}
