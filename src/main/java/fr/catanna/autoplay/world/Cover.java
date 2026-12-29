package fr.catanna.autoplay.world;

public final class Cover {
    private static final int SKY = 80;
    private static final int THICK = 8;

    private Cover() {}

    public static boolean buried(Terrain terrain, int x, int y, int z) {
        int solids = 0;
        for (int height = y + 2; height < y + SKY; height++) {
            if (terrain.at(x, height, z).solid() && ++solids >= THICK) {
                return true;
            }
        }
        return false;
    }
}
