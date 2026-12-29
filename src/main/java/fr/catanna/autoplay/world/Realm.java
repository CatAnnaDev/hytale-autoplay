package fr.catanna.autoplay.world;

import com.hypixel.hytale.builtin.worldgen.biome.Biome;
import com.hypixel.hytale.builtin.worldgen.cave.CaveType;
import com.hypixel.hytale.builtin.worldgen.chunk.ChunkGenerator;
import com.hypixel.hytale.builtin.worldgen.chunk.ZoneBiomeResult;
import com.hypixel.hytale.builtin.worldgen.zone.Zone;
import com.hypixel.hytale.server.core.asset.type.environment.config.Environment;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.npc.NPCPlugin;
import com.hypixel.hytale.server.spawning.SpawningPlugin;
import com.hypixel.hytale.server.spawning.assets.spawns.config.RoleSpawnParameters;
import com.hypixel.hytale.server.spawning.assets.spawns.config.WorldNPCSpawn;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public final class Realm implements Survey {
    private static final String SEA = "Ocean";
    private static final int NO_ENVIRONMENT = -1;
    private static final Site NOWHERE = new Site("INCONNUE", "", Set.of(), false);

    private final World world;
    private final Map<Zone, Map<Biome, Map<Integer, Site>>> sites = new IdentityHashMap<>();

    public Realm(World world) {
        this.world = world;
    }

    @Override
    public synchronized Site at(int x, int z) {
        if (!(world.getChunkStore().getGenerator() instanceof ChunkGenerator generator)) {
            return NOWHERE;
        }
        int seed = (int) world.getWorldConfig().getSeed();
        ZoneBiomeResult place = generator.getZoneBiomeResultAt(seed, x, z);
        Zone zone = place.getZoneResult().getZone();
        Biome biome = place.getBiome();
        int environment = biome.getEnvironmentContainer() == null
            ? NO_ENVIRONMENT : biome.getEnvironmentContainer().getEnvironmentAt(seed, x, z);
        return sites.computeIfAbsent(zone, key -> new IdentityHashMap<>())
            .computeIfAbsent(biome, key -> new HashMap<>())
            .computeIfAbsent(environment, key -> describe(zone, biome, environment));
    }

    private Set<String> game(int environment) {
        IntSet roles = environment == NO_ENVIRONMENT
            ? null : SpawningPlugin.get().getRolesForEnvironment(environment);
        Set<String> names = new HashSet<>();
        if (roles != null) {
            roles.forEach(role -> names.add(NPCPlugin.get().getName(role)));
            names.removeAll(phantoms(environment));
        }
        return names;
    }

    private Site describe(Zone zone, Biome biome, int environment) {
        Set<String> veins = new TreeSet<>();
        if (zone.caveGenerator() != null) {
            for (CaveType cave : zone.caveGenerator().getCaveTypes()) {
                veins.add(cave.getName());
            }
        }
        return new Site(zone.name(), biome.getName(), veins, zone.name().contains(SEA), game(environment),
            name(environment));
    }

    private static String name(int environment) {
        Environment known = environment == NO_ENVIRONMENT ? null : Environment.getAssetMap().getAsset(environment);
        return known == null ? "" : known.getId();
    }

    private static Set<String> phantoms(int environment) {
        Set<String> moonless = new HashSet<>();
        Set<String> living = new HashSet<>();
        for (WorldNPCSpawn spawn : WorldNPCSpawn.getAssetMap().getAssetMap().values()) {
            if (spawn.getEnvironmentIds() == null || !spawn.getEnvironmentIds().contains(environment)) {
                continue;
            }
            for (RoleSpawnParameters creature : spawn.getNPCs() == null
                ? RoleSpawnParameters.EMPTY_ARRAY : spawn.getNPCs()) {
                (never(spawn.getMoonPhaseWeightModifiers()) ? moonless : living).add(creature.getId());
            }
        }
        moonless.removeAll(living);
        return moonless;
    }

    static boolean never(double[] moons) {
        return moons != null && Arrays.stream(moons).allMatch(weight -> weight <= 0);
    }
}
