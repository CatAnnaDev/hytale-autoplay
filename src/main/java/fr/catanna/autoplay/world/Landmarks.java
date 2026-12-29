package fr.catanna.autoplay.world;

import com.hypixel.hytale.builtin.worldgen.chunk.ChunkGenerator;
import com.hypixel.hytale.builtin.worldgen.container.UniquePrefabContainer.UniquePrefabEntry;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.meta.state.BlockMapMarkersResource;
import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.Vector3i;

public final class Landmarks {
    private static final String TEMPLE_WORLD = "forgotten_temple";
    private static final String TEMPLE = "Temple";
    private static final String GATE_ICON = "Temple_Gateway.png";
    private static final String COFFER_NAME = "server.worldevent.cofferGoblin.mapMarker";
    private static final String BREACH_ICON = "GoblinBreach.png";

    private Landmarks() {}

    public static boolean temple(World world) {
        return world.getName().toLowerCase().replace('-', '_').contains(TEMPLE_WORLD);
    }

    public static Vector3i gate(World world, Vector3dc from) {
        Vector3i marked = marker(world, GATE_ICON, from);
        if (marked != null || !(world.getChunkStore().getGenerator() instanceof ChunkGenerator generator)) {
            return marked;
        }
        for (UniquePrefabEntry entry : generator.getUniquePrefabs((int) world.getWorldConfig().getSeed())) {
            if (entry.getName().contains(TEMPLE)) {
                return new Vector3i(entry.getPosition());
            }
        }
        return null;
    }

    public static Vector3i breach(World world, Vector3dc from) {
        return marker(world, BREACH_ICON, from);
    }

    public static List<Vector3i> coffers(World world) {
        List<Vector3i> found = new ArrayList<>();
        BlockMapMarkersResource.get(world).forEach((x, y, z, marker) -> {
            if (COFFER_NAME.equals(marker.getName())) {
                found.add(new Vector3i(x, y, z));
            }
        });
        return found;
    }

    public static boolean breached(World world, Vector3i place) {
        return place.equals(marker(world, BREACH_ICON, new Vector3d(place)));
    }

    private static Vector3i marker(World world, String icon, Vector3dc from) {
        Vector3i[] nearest = new Vector3i[1];
        BlockMapMarkersResource.get(world).forEach((x, y, z, marker) -> {
            if (icon.equals(marker.getIcon()) && (nearest[0] == null
                || from.distanceSquared(x, y, z) < from.distanceSquared(nearest[0].x, nearest[0].y, nearest[0].z))) {
                nearest[0] = new Vector3i(x, y, z);
            }
        });
        return nearest[0];
    }
}
