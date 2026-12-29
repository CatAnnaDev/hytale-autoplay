package fr.catanna.autoplay.behavior;

final class Vesper {
    enum Choice { STAY, HOME, BED, CAMP, COCOON }

    record Evening(double nightLeft, double handicap, double bedTrek, double homeTrek, double campSeconds) {}

    static final double NEVER = Double.POSITIVE_INFINITY;
    static final double HELPLESS = 1;
    private static final double NAP_SECONDS = 7;
    private static final double CLOSING_SECONDS = 15;
    private static final double MARGIN = 1.5;
    private static final double PITCH_SECONDS = 25;
    private static final double SECONDS_PER_BRICK = 0.6;
    private static final double SECONDS_PER_DIG = 1.5;
    private static final double LOST_HOME_SECONDS = 120;

    private Vesper() {}

    static Choice choose(Evening evening) {
        double worth = evening.nightLeft * evening.handicap / MARGIN;
        double bed = 2 * evening.bedTrek + CLOSING_SECONDS + NAP_SECONDS;
        double home = 2 * evening.homeTrek + CLOSING_SECONDS + NAP_SECONDS;
        double camp = evening.campSeconds + NAP_SECONDS;
        double least = Math.min(bed, Math.min(home, camp));
        if (least < worth) {
            return least == bed ? Choice.BED : least == home ? Choice.HOME : Choice.CAMP;
        }
        return evening.handicap >= HELPLESS ? Choice.COCOON : Choice.STAY;
    }

    static double campSeconds(int bricks, int needed, boolean losesHome) {
        return PITCH_SECONDS + needed * SECONDS_PER_BRICK + Math.max(0, needed - bricks) * SECONDS_PER_DIG
            + (losesHome ? LOST_HOME_SECONDS : 0);
    }

    static double skipped(double before, double after, double spent) {
        return Math.max(0, before - (after > before ? 0 : after) - spent);
    }
}
