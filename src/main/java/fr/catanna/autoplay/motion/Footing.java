package fr.catanna.autoplay.motion;

record Footing(double kerb, double height, double carry, double crest) {
    static final Footing LEVEL = new Footing(0, Double.POSITIVE_INFINITY, 0, 0);
}
