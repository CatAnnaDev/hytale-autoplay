package fr.catanna.autoplay.motion;

public interface Works {
    double IMPOSSIBLE = Double.POSITIVE_INFINITY;

    Works NONE = new Works() {
        @Override
        public double effort(int x, int y, int z) {
            return IMPOSSIBLE;
        }

        @Override
        public int bricks() {
            return 0;
        }
    };

    double effort(int x, int y, int z);

    int bricks();

    default double peril(int x, int y, int z) {
        return 0;
    }
}
