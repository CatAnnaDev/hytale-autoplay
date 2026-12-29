package fr.catanna.autoplay.world;

public record Charted(Survey survey, Chart chart) implements Survey {
    private static final int SPAN = 64;
    private static final int STEP = 2 * Chart.TILE;
    private static final double CONFIDENT = 0.5;
    private static final double SCAR = 2;

    @Override
    public Site at(int x, int z) {
        return survey.at(x, z);
    }

    @Override
    public double hardship(int x, int z) {
        double total = 0;
        int known = 0;
        int samples = 0;
        for (int dx = -SPAN / 2; dx < SPAN / 2; dx += STEP) {
            for (int dz = -SPAN / 2; dz < SPAN / 2; dz += STEP) {
                short tile = chart.at(x + dx, z + dz);
                samples++;
                if (Chart.ground(tile) != Chart.Ground.UNKNOWN) {
                    known++;
                    total += toll(Chart.ground(tile)) + SCAR * Chart.scars(tile);
                }
            }
        }
        return known < samples * CONFIDENT ? UNCHARTED : total / known;
    }

    public static double toll(Chart.Ground ground) {
        return switch (ground) {
            case UNKNOWN -> 1.3;
            case LAND -> 1;
            case WATER -> 2;
            case STEEP -> 3;
            case LAVA -> 30;
        };
    }
}
