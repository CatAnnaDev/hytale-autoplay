package fr.catanna.autoplay.world;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

public final class Enclosure {
    private static final int LARGEST = 400;
    private static final int[][] NEIGHBOURS =
        {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private Enclosure() {}

    public static boolean closed(Terrain terrain, int x, int y, int z) {
        if (terrain.at(x, y, z) != Terrain.Cell.OPEN) {
            return false;
        }
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        seen.add(Region.key(0, LARGEST, 0));
        queue.enqueue(Region.key(0, LARGEST, 0));
        while (!queue.isEmpty()) {
            long cell = queue.dequeueLong();
            int dx = (int) (cell >> 38);
            int dz = (int) (cell << 26 >> 38);
            int dy = (int) (cell & 0xFFFL) - LARGEST;
            for (int[] side : NEIGHBOURS) {
                long next = Region.key(dx + side[0], dy + side[1] + LARGEST, dz + side[2]);
                if (seen.contains(next)) {
                    continue;
                }
                Terrain.Cell content = terrain.at(x + dx + side[0], y + dy + side[1], z + dz + side[2]);
                if (content.solid() || content == Terrain.Cell.DOOR) {
                    continue;
                }
                if (content == Terrain.Cell.DANGER || seen.size() >= LARGEST) {
                    return false;
                }
                seen.add(next);
                queue.enqueue(next);
            }
        }
        return true;
    }
}
