package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.motion.PathFinder;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import org.joml.Vector3i;

final class Berth {
    static final int FRONT = 2;
    private static final int HALF = 2;
    private static final int HEIGHT = 3;

    private Berth() {}

    static Vector3i find(Kit kit, Self self) {
        Terrain terrain = kit.legs().terrain();
        Vector3i[] chosen = new Vector3i[1];
        return kit.legs().stand(self.position(), cell -> {
            for (int side = -FRONT; side <= FRONT; side += 2 * FRONT) {
                if (clear(terrain, cell.x(), cell.y(), cell.z() + side)) {
                    chosen[0] = new Vector3i(cell.x(), cell.y(), cell.z() + side);
                    return true;
                }
            }
            return false;
        }) ? chosen[0] : null;
    }

    static boolean faces(PathFinder.Step cell, Vector3i pad) {
        return cell.x() == pad.x && Math.abs(cell.y() - pad.y) <= 1 && Math.abs(cell.z() - pad.z) == FRONT;
    }

    static boolean clear(Terrain terrain, int x, int y, int z) {
        for (int column = x - HALF; column <= x + HALF; column++) {
            for (int row = z - HALF; row <= z + HALF; row++) {
                if (terrain.at(column, y - 1, row) != Terrain.Cell.SOLID) {
                    return false;
                }
                for (int height = y; height < y + HEIGHT; height++) {
                    if (terrain.at(column, height, row) != Terrain.Cell.OPEN) {
                        return false;
                    }
                }
            }
        }
        return true;
    }
}
