package fr.catanna.autoplay.world;

import fr.catanna.autoplay.world.Chart.Ground;
import fr.catanna.autoplay.world.Terrain.Cell;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

public final class Surveyor {
    private static final int CHUNK = 32;
    private static final int TOP = 319;
    private static final int THICKNESS = 4;
    private static final int CLIFF = 4;
    private static final int COLUMNS = 4;
    private static final int UNREADABLE = -1;

    private final Chart chart;
    private final LongOpenHashSet surveyed = new LongOpenHashSet();

    public Surveyor(Chart chart) {
        this.chart = chart;
    }

    public synchronized int survey(Terrain terrain, int x, int z, int radius, int budget) {
        int done = 0;
        for (int ring = 0; ring <= radius; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    int chunkX = (x >> 5) + dx;
                    int chunkZ = (z >> 5) + dz;
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring || surveyed.contains(Chart.key(chunkX, chunkZ))) {
                        continue;
                    }
                    if (done == budget) {
                        return done;
                    }
                    short[] tiles = read(terrain, chunkX, chunkZ);
                    if (tiles != null) {
                        surveyed.add(Chart.key(chunkX, chunkZ));
                        chart.record(chunkX, chunkZ, tiles);
                        done++;
                    }
                }
            }
        }
        return done;
    }

    static short[] read(Terrain terrain, int chunkX, int chunkZ) {
        short[] tiles = new short[Chart.SIDE * Chart.SIDE];
        for (int index = 0; index < tiles.length; index++) {
            int x = chunkX * CHUNK + index / Chart.SIDE * Chart.TILE;
            int z = chunkZ * CHUNK + index % Chart.SIDE * Chart.TILE;
            int tile = tile(terrain, x, z);
            if (tile == UNREADABLE) {
                return null;
            }
            tiles[index] = (short) tile;
        }
        return tiles;
    }

    private static int tile(Terrain terrain, int x, int z) {
        int lowest = Integer.MAX_VALUE;
        int highest = 0;
        int wet = 0;
        for (int column = 0; column < COLUMNS; column++) {
            int columnX = x + 1 + (column & 1) * 2;
            int columnZ = z + 1 + (column >> 1) * 2;
            if (terrain.at(columnX, TOP, columnZ).solid()) {
                return UNREADABLE;
            }
            int ground = ground(terrain, columnX, columnZ);
            Cell cell = terrain.at(columnX, ground, columnZ);
            if (cell == Cell.DANGER || terrain.at(columnX, Math.max(0, ground - 1), columnZ) == Cell.DANGER) {
                return Chart.tile(Ground.LAVA, ground);
            }
            wet += cell == Cell.WATER ? 1 : 0;
            lowest = Math.min(lowest, ground);
            highest = Math.max(highest, ground);
        }
        Ground kind = wet * 2 >= COLUMNS ? Ground.WATER : highest - lowest > CLIFF ? Ground.STEEP : Ground.LAND;
        return Chart.tile(kind, lowest);
    }

    public static int ground(Terrain terrain, int x, int z) {
        int roof = 0;
        for (int y = TOP; y > THICKNESS; y--) {
            Cell cell = terrain.at(x, y, z);
            if (cell == Cell.OPEN) {
                continue;
            }
            if (cell == Cell.WATER || cell == Cell.DANGER) {
                return y;
            }
            roof = roof == 0 ? y + 1 : roof;
            if (massive(terrain, x, y, z)) {
                return y + 1;
            }
        }
        return roof;
    }

    private static boolean massive(Terrain terrain, int x, int y, int z) {
        for (int depth = 1; depth < THICKNESS; depth++) {
            if (!terrain.at(x, y - depth, z).solid()) {
                return false;
            }
        }
        return true;
    }
}
