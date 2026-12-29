package fr.catanna.autoplay.world;

import java.util.List;
import org.joml.Vector3dc;
import org.joml.Vector3i;

public final class Descent {
    public enum Kind { WALK, PLUNGE, SWITCH, ARENA }

    public record Stop(Kind kind, String name, Vector3i place) {
        private Stop(Kind kind, String name, int x, int y, int z) {
            this(kind, name, new Vector3i(x, y, z));
        }

        public double distance(Vector3dc from) {
            return from.distance(place.x + 0.5, place.y, place.z + 0.5);
        }
    }

    public static final List<Stop> DEEPWORKS = List.of(
        new Stop(Kind.WALK, "le conduit", 0, 288, 0),
        new Stop(Kind.PLUNGE, "le fond du conduit", -3, 172, -2),
        new Stop(Kind.WALK, "le relais 1", 77, 171, -82),
        new Stop(Kind.WALK, "le relais 2", 151, 153, -34),
        new Stop(Kind.SWITCH, "le premier generateur", 233, 154, -6),
        new Stop(Kind.SWITCH, "le second generateur", 233, 151, 25),
        new Stop(Kind.WALK, "la porte des dechets", 235, 142, 17),
        new Stop(Kind.WALK, "le relais 3", 256, 142, 16),
        new Stop(Kind.WALK, "le relais 4", 266, 135, -36),
        new Stop(Kind.WALK, "l'arene du Maitre des festins", 290, 135, -50),
        new Stop(Kind.WALK, "le relais 5", 297, 132, -75),
        new Stop(Kind.WALK, "le relais 6", 291, 122, -205),
        new Stop(Kind.WALK, "le relais 7", 251, 108, -119),
        new Stop(Kind.WALK, "le relais 8", 138, 92, -132),
        new Stop(Kind.WALK, "le relais 9", 184, 82, -203),
        new Stop(Kind.WALK, "le relais 10", 169, 95, -280),
        new Stop(Kind.ARENA, "l'arene du Gobliterator", 176, 95, -368));

    private Descent() {}

    public static int resume(List<Stop> route, Vector3dc position, int reached) {
        int nearest = 0;
        double least = Double.POSITIVE_INFINITY;
        for (int index = 0; index <= Math.min(reached, route.size() - 1); index++) {
            double distance = route.get(index).distance(position);
            if (distance < least) {
                least = distance;
                nearest = index;
            }
        }
        return nearest;
    }
}
