package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Terrain;
import java.util.Arrays;

final class Glance implements Terrain {
    private static final int BITS = 14;
    private static final long MIX = 0x9E3779B97F4A7C15L;
    private static final long VACANT = -1;

    private final Terrain terrain;
    private final long[] keys = new long[1 << BITS];
    private final Cell[] cells = new Cell[1 << BITS];

    Glance(Terrain terrain) {
        this.terrain = terrain;
        forget();
    }

    void forget() {
        Arrays.fill(keys, VACANT);
    }

    @Override
    public Cell at(int x, int y, int z) {
        long key = (x & 0x3FFFFFFL) << 36 | (z & 0x3FFFFFFL) << 10 | y & 0x3FFL;
        int slot = (int) (key * MIX >>> 64 - BITS);
        if (keys[slot] != key) {
            cells[slot] = terrain.at(x, y, z);
            keys[slot] = key;
        }
        return cells[slot];
    }

    @Override
    public boolean tight(int x, int y, int z) {
        return terrain.tight(x, y, z);
    }

    @Override
    public boolean ramp(int fromX, int fromY, int fromZ, int x, int y, int z) {
        return terrain.ramp(fromX, fromY, fromZ, x, y, z);
    }
}
