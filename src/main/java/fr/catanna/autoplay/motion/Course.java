package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Chart;
import fr.catanna.autoplay.world.Chart.Ground;
import fr.catanna.autoplay.world.Charted;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.Arrays;

final class Course {
    private static final int MAX_TILES = 24_000;
    private static final int NONE = -1;
    private static final double SCAR = 6;
    private static final double SLOPE = 0.4;
    private static final double CLIFF = 5;
    private static final int CLIMBABLE = 4;

    private final Chart chart;
    private final int goalX;
    private final int goalZ;
    private final Long2IntOpenHashMap indices = new Long2IntOpenHashMap();
    private final Frontier open = new Frontier();
    private long[] tiles = new long[1024];
    private double[] costs = new double[1024];
    private int[] origins = new int[1024];
    private boolean[] closed = new boolean[1024];
    private int count;
    private int chunkX = Integer.MIN_VALUE;
    private int chunkZ;
    private short[] chunk;

    private Course(Chart chart, int goalX, int goalZ) {
        this.chart = chart;
        this.goalX = goalX;
        this.goalZ = goalZ;
        indices.defaultReturnValue(NONE);
    }

    record Way(int[] xs, int[] zs, double[] costs, double cost, double wet) {}

    static Way plot(Chart chart, int fromX, int fromZ, int toX, int toZ) {
        return new Course(chart, tile(toX), tile(toZ)).search(tile(fromX), tile(fromZ));
    }

    private Way search(int x, int z) {
        int start = index(x, z);
        costs[start] = 0;
        open.offer(start, 0);
        for (int expansions = 0; expansions < MAX_TILES && !open.isEmpty(); expansions++) {
            int current = open.poll();
            if (closed[current]) {
                continue;
            }
            closed[current] = true;
            int tileX = (int) (tiles[current] >> 32);
            int tileZ = (int) tiles[current];
            if (tileX == goalX && tileZ == goalZ) {
                return trace(current);
            }
            short from = read(tileX, tileZ);
            for (int[] direction : Strides.DIRECTIONS) {
                int nextX = tileX + direction[0];
                int nextZ = tileZ + direction[1];
                int next = index(nextX, nextZ);
                if (closed[next]) {
                    continue;
                }
                double length = direction[0] != 0 && direction[1] != 0 ? Strides.DIAGONAL : 1;
                double total = costs[current] + Chart.TILE * length * toll(from, read(nextX, nextZ));
                if (total < costs[next]) {
                    costs[next] = total;
                    origins[next] = current;
                    open.offer(next, total + remaining(nextX, nextZ));
                }
            }
        }
        return null;
    }

    static double toll(short from, short to) {
        Ground ground = Chart.ground(to);
        double toll = Charted.toll(ground) + SCAR * Chart.scars(to);
        if (ground == Ground.UNKNOWN || Chart.ground(from) == Ground.UNKNOWN) {
            return toll;
        }
        int slope = Math.abs(Chart.height(to) - Chart.height(from));
        return toll + SLOPE * slope / Chart.TILE + (slope > CLIMBABLE ? CLIFF : 0);
    }

    private double remaining(int x, int z) {
        int dx = Math.abs(goalX - x);
        int dz = Math.abs(goalZ - z);
        return Chart.TILE * (Math.max(dx, dz) + (Strides.DIAGONAL - 1) * Math.min(dx, dz));
    }

    private short read(int x, int z) {
        int column = Math.floorDiv(x, Chart.SIDE);
        int row = Math.floorDiv(z, Chart.SIDE);
        if (column != chunkX || row != chunkZ) {
            chunkX = column;
            chunkZ = row;
            chunk = chart.chunk(column, row);
        }
        return chunk[(x - column * Chart.SIDE) * Chart.SIDE + z - row * Chart.SIDE];
    }

    private int index(int x, int z) {
        long key = Chart.key(x, z);
        int known = indices.get(key);
        if (known != NONE) {
            return known;
        }
        if (count == costs.length) {
            tiles = Arrays.copyOf(tiles, count * 2);
            costs = Arrays.copyOf(costs, count * 2);
            origins = Arrays.copyOf(origins, count * 2);
            closed = Arrays.copyOf(closed, count * 2);
        }
        tiles[count] = key;
        costs[count] = Double.POSITIVE_INFINITY;
        origins[count] = NONE;
        indices.put(key, count);
        return count++;
    }

    private Way trace(int end) {
        IntArrayList nodes = new IntArrayList();
        for (int node = end; node != NONE; node = origins[node]) {
            nodes.add(node);
        }
        int size = nodes.size();
        int[] xs = new int[size];
        int[] zs = new int[size];
        double[] spent = new double[size];
        double wet = 0;
        for (int step = 0; step < size; step++) {
            int node = nodes.getInt(size - 1 - step);
            int tileX = (int) (tiles[node] >> 32);
            int tileZ = (int) tiles[node];
            xs[step] = tileX * Chart.TILE + 1;
            zs[step] = tileZ * Chart.TILE + 1;
            spent[step] = costs[node];
            wet += Chart.ground(read(tileX, tileZ)) == Ground.WATER ? 1.0 / size : 0;
        }
        return new Way(xs, zs, spent, costs[end], wet);
    }

    private static int tile(int coordinate) {
        return Math.floorDiv(coordinate, Chart.TILE);
    }
}
