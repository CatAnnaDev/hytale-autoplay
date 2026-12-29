package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.world.Blueprint;
import org.joml.Vector3i;

interface Grounds {
    enum Ground { FREE, LOOSE, FOREIGN }

    Ground at(Vector3i place);

    boolean matches(Blueprint.Piece piece);

    boolean relic(Vector3i cell);

    boolean bears(Vector3i cell);

    boolean rests(Blueprint.Piece piece);

    boolean supplied(String item);

    int bricks();
}
