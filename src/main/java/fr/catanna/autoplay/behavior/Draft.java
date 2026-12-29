package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.world.Blueprint;
import fr.catanna.autoplay.world.Terrain;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.joml.Vector3i;

record Draft(Terrain terrain, Grounds site, Blueprint plan, Set<Vector3i> props, boolean repairing) {
    List<Vector3i> missing(Foreman foreman) {
        List<Vector3i> cells = new ArrayList<>();
        for (Blueprint.Piece piece : foreman.remaining()) {
            cells.add(piece.cell());
            cells.addAll(piece.covers());
        }
        return cells;
    }

    Set<Vector3i> clearing(Foreman foreman) {
        Set<Vector3i> cells = new HashSet<>(missing(foreman));
        if (!repairing) {
            plan.hollow().stream().filter(cell -> !props.contains(cell)).forEach(cells::add);
        }
        cells.removeIf(cell -> site.at(cell) != Grounds.Ground.LOOSE);
        Set<Vector3i> occupied = new HashSet<>();
        for (Blueprint.Piece piece : plan.pieces()) {
            occupied.add(piece.cell());
            occupied.addAll(piece.covers());
        }
        for (Vector3i prop : props) {
            if (!occupied.contains(prop) && terrain.at(prop.x, prop.y, prop.z).solid()) {
                cells.add(prop);
            }
        }
        return cells;
    }
}
