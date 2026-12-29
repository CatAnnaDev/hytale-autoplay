package fr.catanna.autoplay.combat;

import org.joml.Vector3d;
import org.joml.Vector3dc;

public record Arena(double x, double z, double radius, Vector3dc remedy) {
    public static final Arena GOBLITERATOR = new Arena(176.5, -379.5, 21, new Vector3d(195.5, 95, -386.5));
    public static final Arena FEASTMASTER = new Arena(290.5, -50, 11, null);

    public static Arena of(Phase phase) {
        return phase.gobliterator() ? GOBLITERATOR : FEASTMASTER;
    }

    Vector3d clamp(double wantedX, double wantedZ) {
        double dx = wantedX - x;
        double dz = wantedZ - z;
        double distance = Math.hypot(dx, dz);
        double share = distance > radius ? radius / distance : 1;
        return new Vector3d(x + dx * share, 0, z + dz * share);
    }
}
