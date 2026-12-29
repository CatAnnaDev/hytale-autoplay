package fr.catanna.autoplay.world;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

public final class Chart {
    public enum Ground { UNKNOWN, LAND, WATER, LAVA, STEEP }

    public static final int TILE = 4;
    public static final int SIDE = 8;
    static final int CAPACITY = 16_384;

    private static final Ground[] GROUNDS = Ground.values();
    private static final int CHUNK_BITS = 5;
    private static final int HEIGHT_MASK = 0x1FF;
    private static final int GROUND_SHIFT = 9;
    private static final int GROUND_MASK = 7;
    private static final int SCAR_SHIFT = 12;
    private static final int MAX_SCARS = 3;
    private static final short[] BLANK = new short[SIDE * SIDE];

    private final Long2ObjectLinkedOpenHashMap<short[]> chunks = new Long2ObjectLinkedOpenHashMap<>();
    private boolean changed;

    public static short tile(Ground ground, int height) {
        return (short) (ground.ordinal() << GROUND_SHIFT | height & HEIGHT_MASK);
    }

    public static Ground ground(short tile) {
        return GROUNDS[Math.min(tile >> GROUND_SHIFT & GROUND_MASK, GROUNDS.length - 1)];
    }

    public static int height(short tile) {
        return tile & HEIGHT_MASK;
    }

    public static int scars(short tile) {
        return tile >> SCAR_SHIFT & MAX_SCARS;
    }

    public static long key(int chunkX, int chunkZ) {
        return (long) chunkX << 32 | chunkZ & 0xFFFFFFFFL;
    }

    public static int index(int x, int z) {
        return (x & 31) / TILE * SIDE + (z & 31) / TILE;
    }

    public synchronized short[] chunk(int chunkX, int chunkZ) {
        return chunks.getOrDefault(key(chunkX, chunkZ), BLANK);
    }

    public short at(int x, int z) {
        return chunk(x >> CHUNK_BITS, z >> CHUNK_BITS)[index(x, z)];
    }

    public synchronized int size() {
        return chunks.size();
    }

    public synchronized void record(int chunkX, int chunkZ, short[] tiles) {
        short[] known = chunks.get(key(chunkX, chunkZ));
        short[] merged = tiles.clone();
        boolean same = known != null;
        for (int index = 0; index < merged.length; index++) {
            if (known != null) {
                merged[index] |= (short) (known[index] & MAX_SCARS << SCAR_SHIFT);
                same &= merged[index] == known[index];
            }
        }
        store(key(chunkX, chunkZ), merged);
        changed |= !same;
    }

    public synchronized void scar(int x, int z) {
        long key = key(x >> CHUNK_BITS, z >> CHUNK_BITS);
        short[] tiles = chunks.getOrDefault(key, BLANK).clone();
        int index = index(x, z);
        int scars = Math.min(MAX_SCARS, scars(tiles[index]) + 1);
        tiles[index] = (short) (tiles[index] & ~(MAX_SCARS << SCAR_SHIFT) | scars << SCAR_SHIFT);
        store(key, tiles);
        changed = true;
    }

    private void store(long key, short[] tiles) {
        chunks.putAndMoveToLast(key, tiles);
        while (chunks.size() > CAPACITY) {
            chunks.removeFirst();
        }
    }

    synchronized boolean settle() {
        boolean before = changed;
        changed = false;
        return before;
    }

    private synchronized Long2ObjectLinkedOpenHashMap<short[]> copy() {
        return new Long2ObjectLinkedOpenHashMap<>(chunks);
    }

    void write(DataOutputStream out) throws IOException {
        Long2ObjectLinkedOpenHashMap<short[]> copy = copy();
        out.writeInt(copy.size());
        for (var entry : copy.long2ObjectEntrySet()) {
            out.writeLong(entry.getLongKey());
            for (short tile : entry.getValue()) {
                out.writeShort(tile);
            }
        }
    }

    synchronized void read(DataInputStream in) throws IOException {
        int count = in.readInt();
        for (int entry = 0; entry < count; entry++) {
            long key = in.readLong();
            short[] tiles = new short[SIDE * SIDE];
            for (int index = 0; index < tiles.length; index++) {
                tiles[index] = in.readShort();
            }
            store(key, tiles);
        }
    }
}
