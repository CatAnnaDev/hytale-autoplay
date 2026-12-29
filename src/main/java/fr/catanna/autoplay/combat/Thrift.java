package fr.catanna.autoplay.combat;

final class Thrift {
    private static final double PETTY = 0.08;
    private static final double SERIOUS = 0.15;
    private static final double DEADLY = 0.6;

    private Thrift() {}

    static boolean answers(double blow, double health, double most, double breath, boolean crowded, boolean flying) {
        double share = blow / Math.max(1, health);
        if (!crowded) {
            return !flying || share >= PETTY;
        }
        return (blow >= SERIOUS * most || share >= DEADLY) && breath >= Sidestep.COST;
    }
}
