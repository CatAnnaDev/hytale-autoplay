package fr.catanna.autoplay.motion;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;

public final class Explorer {
    public record Target(int x, int z) {}

    private static final int HEADINGS = 16;
    private static final int RANGE = 110;
    private static final int CELL_BITS = 4;
    private static final double TURN_COST = 0.35;

    private final Long2IntOpenHashMap visits = new Long2IntOpenHashMap();
    private int heading;

    public void visit(int x, int z) {
        visits.addTo(cell(x, z), 1);
    }

    public void blocked(Target target) {
        visits.addTo(cell(target.x, target.z), 8);
    }

    public Target next(int x, int z) {
        Target best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        int bestHeading = heading;
        for (int candidate = 0; candidate < HEADINGS; candidate++) {
            double angle = 2 * Math.PI * candidate / HEADINGS;
            int targetX = x + (int) Math.round(Math.cos(angle) * RANGE);
            int targetZ = z + (int) Math.round(Math.sin(angle) * RANGE);
            int gap = Math.abs(candidate - heading);
            double score = visits.get(cell(targetX, targetZ))
                + visits.get(cell((x + targetX) / 2, (z + targetZ) / 2))
                + Math.min(gap, HEADINGS - gap) * TURN_COST;
            if (score < bestScore) {
                bestScore = score;
                best = new Target(targetX, targetZ);
                bestHeading = candidate;
            }
        }
        heading = bestHeading;
        return best;
    }

    private static long cell(int x, int z) {
        return (long) (x >> CELL_BITS) << 32 | (z >> CELL_BITS) & 0xFFFFFFFFL;
    }
}
