package fr.catanna.autoplay.world;

import com.hypixel.hytale.builtin.worldgen.cave.Cave;
import com.hypixel.hytale.builtin.worldgen.cave.CaveType;
import com.hypixel.hytale.builtin.worldgen.cave.element.CaveNode;
import com.hypixel.hytale.builtin.worldgen.chunk.ChunkGenerator;
import com.hypixel.hytale.builtin.worldgen.util.bounds.IWorldBounds;
import com.hypixel.hytale.builtin.worldgen.util.bounds.WorldBounds;
import com.hypixel.hytale.builtin.worldgen.zone.Zone;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.server.core.universe.world.World;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import org.joml.Vector3i;

public final class Dens {
    public record Den(String name, int x, int z, List<Vector3i> rooms) {}

    private static final int CHUNK = 32;

    private Dens() {}

    public static List<Den> around(World world, String name, double x, double z, double range) {
        if (!(world.getChunkStore().getGenerator() instanceof ChunkGenerator generator)) {
            return List.of();
        }
        ChunkGenerator.getResource().bind(generator);
        int seed = (int) world.getWorldConfig().getSeed();
        List<Den> dens = new ArrayList<>();
        for (Zone zone : generator.getZonePatternProvider().getZones()) {
            if (zone.caveGenerator() == null) {
                continue;
            }
            for (CaveType cave : zone.caveGenerator().getCaveTypes()) {
                if (cave.getName().contains(name)) {
                    cave.getEntryPointGenerator().collect(seed, x - range, z - range, x + range, z + range,
                        (pointX, pointZ) -> open(generator, seed, zone, cave, floor(pointX), floor(pointZ), dens));
                }
            }
        }
        dens.sort((left, right) -> Double.compare(Math.hypot(left.x - x, left.z - z), Math.hypot(right.x - x, right.z - z)));
        return dens;
    }

    public static List<String> names(World world) {
        List<String> names = new ArrayList<>();
        if (world.getChunkStore().getGenerator() instanceof ChunkGenerator generator) {
            for (Zone zone : generator.getZonePatternProvider().getZones()) {
                int caves = zone.caveGenerator() == null ? 0 : zone.caveGenerator().getCaveTypes().length;
                for (int index = 0; index < caves; index++) {
                    names.add(zone.name() + ":" + zone.caveGenerator().getCaveTypes()[index].getName());
                }
            }
        }
        return names;
    }

    private static void open(ChunkGenerator generator, int seed, Zone zone, CaveType type, int x, int z, List<Den> dens) {
        if (generator.getZoneBiomeResultAt(seed, x, z).getZoneResult().getZone() == zone && type.isEntryThreshold(seed, x, z)) {
            List<Vector3i> rooms = rooms(generator.getCave(type, seed, x, z));
            if (!rooms.isEmpty()) {
                dens.add(new Den(type.getName(), x, z, rooms));
            }
        }
    }

    private static List<Vector3i> rooms(Cave cave) {
        Set<CaveNode> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        List<Vector3i> rooms = new ArrayList<>();
        WorldBounds bounds = cave.getBounds();
        for (int x = bounds.getLowBoundX(); x < bounds.getHighBoundX() + CHUNK; x += CHUNK) {
            for (int z = bounds.getLowBoundZ(); z < bounds.getHighBoundZ() + CHUNK; z += CHUNK) {
                long chunk = ChunkUtil.indexChunkFromBlock(x, z);
                if (!cave.contains(chunk)) {
                    continue;
                }
                for (CaveNode node : cave.getCaveNodes(chunk)) {
                    if (seen.add(node)) {
                        IWorldBounds room = node.getBounds();
                        rooms.add(new Vector3i((room.getLowBoundX() + room.getHighBoundX()) / 2, room.getLowBoundY() + 1,
                            (room.getLowBoundZ() + room.getHighBoundZ()) / 2));
                    }
                }
            }
        }
        rooms.sort((left, right) -> Integer.compare(right.y, left.y));
        return List.copyOf(rooms);
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}
