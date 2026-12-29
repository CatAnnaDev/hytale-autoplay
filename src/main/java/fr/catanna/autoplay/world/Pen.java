package fr.catanna.autoplay.world;

import com.hypixel.hytale.server.core.modules.debug.DebugUtils;
import com.hypixel.hytale.server.core.universe.world.World;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.Vector3f;

final class Pen {
    private static final double EDGE_WIDTH = 0.035;
    private static final double MARGIN = 0.04;
    private static final double SMALLEST = 0.35;

    private Pen() {}

    static void box(World world, double x, double y, double z, double width, double height, double depth,
                    Vector3f color, double scale, float seconds) {
        double thickness = EDGE_WIDTH * scale;
        double halfX = (Math.max(width, SMALLEST) + MARGIN) / 2 * scale;
        double halfY = (Math.max(height, SMALLEST) + MARGIN) / 2 * scale;
        double halfZ = (Math.max(depth, SMALLEST) + MARGIN) / 2 * scale;
        for (int first = -1; first <= 1; first += 2) {
            for (int second = -1; second <= 1; second += 2) {
                line(world, x - halfX, y + first * halfY, z + second * halfZ,
                    x + halfX, y + first * halfY, z + second * halfZ, color, thickness, seconds);
                line(world, x + first * halfX, y - halfY, z + second * halfZ,
                    x + first * halfX, y + halfY, z + second * halfZ, color, thickness, seconds);
                line(world, x + first * halfX, y + second * halfY, z - halfZ,
                    x + first * halfX, y + second * halfY, z + halfZ, color, thickness, seconds);
            }
        }
    }

    static void line(World world, double fromX, double fromY, double fromZ, double toX, double toY, double toZ,
                     Vector3f color, double width, float seconds) {
        DebugUtils.addLine(world, fromX, fromY, fromZ, toX, toY, toZ, color, width, seconds,
            DebugUtils.FLAG_NO_WIREFRAME);
    }

    static void line(World world, Vector3dc from, Vector3dc to, Vector3f color, double width, float seconds) {
        line(world, from.x(), from.y(), from.z(), to.x(), to.y(), to.z(), color, width, seconds);
    }

    static void label(World world, double x, double y, double z, String text, Vector3f color, double size,
                      float seconds) {
        DebugUtils.addText(world, new Vector3d(x, y, z), text, color, size, seconds);
    }
}
