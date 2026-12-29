package fr.catanna.autoplay.world;

interface Narrows {
    int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    Terrain.Cell bare(int x, int y, int z);

    boolean gateway(int x, int y, int z);

    default boolean cramped(int x, int y, int z) {
        if (bare(x, y + 2, z).solid()) {
            return true;
        }
        for (int[] side : SIDES) {
            int nearX = x + side[0];
            int nearZ = z + side[1];
            if (bare(nearX, y + 2, nearZ).solid() && !bare(nearX, y, nearZ).solid()
                && !bare(nearX, y + 1, nearZ).solid()) {
                return true;
            }
        }
        return false;
    }

    default boolean flanked(int x, int y, int z) {
        for (int[] side : SIDES) {
            if (gateway(x + side[0], y, z + side[1])) {
                return true;
            }
        }
        return gateway(x, y, z);
    }
}
