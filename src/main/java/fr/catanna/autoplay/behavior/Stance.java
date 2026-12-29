package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.motion.PathFinder;
import fr.catanna.autoplay.motion.PathFinder.Step;
import fr.catanna.autoplay.world.Blueprint.Box;
import fr.catanna.autoplay.world.Blueprint.Piece;
import fr.catanna.autoplay.world.Grasp;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import java.util.Set;
import org.joml.Vector3dc;
import org.joml.Vector3i;

final class Stance {
    private static final double REACH = 3.8;
    private static final double GIRTH = 0.85;
    private static final int DETOUR = 2;

    private final Terrain terrain;
    private final Grounds site;
    private final Box box;
    private final Set<Vector3i> props;
    private final PathFinder paths;
    private final PathFinder exits;
    private Foreman.Job tried;

    Stance(Terrain terrain, Grounds site, Box box, Set<Vector3i> props) {
        this.terrain = terrain;
        this.site = site;
        this.box = box;
        this.props = props;
        paths = new PathFinder(this::foreseen);
        exits = new PathFinder(terrain);
    }

    void renew() {
        exits.renew();
    }

    Vector3i below(Step stand) {
        return new Vector3i(stand.x(), stand.y() - 1, stand.z());
    }

    boolean able(Step stand, Step refuge, Foreman.Job job) {
        double x = stand.x() + 0.5;
        double y = stand.y() + Self.EYE_HEIGHT;
        double z = stand.z() + 0.5;
        Vector3i cell = job.cell();
        if (!Grasp.near(x, y, z, cell, REACH)) {
            return false;
        }
        if (job.kind() == Foreman.Kind.DIG) {
            return cell.equals(below(stand)) ? terrain.at(cell.x, cell.y - 1, cell.z).solid()
                : Grasp.surface(terrain, x, y, z, cell, REACH) != null;
        }
        Piece piece = job.piece();
        return clears(stand, piece) && site.supplied(piece.item()) && site.rests(piece)
            && Grasp.anchor(terrain, x, y, z, cell, REACH) != null && free(refuge, job);
    }

    static Vector3i foot(Terrain terrain, Vector3dc position) {
        return new Vector3i((int) Math.floor(position.x()), terrain.footing(position.x(), position.y(), position.z()),
            (int) Math.floor(position.z()));
    }

    static boolean holds(Terrain terrain, Vector3dc position, Vector3i here, Foreman.Job job) {
        Step stand = job.stand();
        if (job.kind() == Foreman.Kind.RAISE || here.x != stand.x() || here.y != stand.y() || here.z != stand.z()) {
            return false;
        }
        double eye = position.y() + Self.EYE_HEIGHT;
        return job.kind() == Foreman.Kind.DIG
            ? Grasp.surface(terrain, position.x(), eye, position.z(), job.cell(), Poise.REACH) != null
            : !brushes(position, here.y, job.piece())
                && Grasp.anchor(terrain, position.x(), eye, position.z(), job.cell(), Poise.REACH) != null;
    }

    private static boolean brushes(Vector3dc position, int feet, Piece piece) {
        return brushes(position, feet, piece.cell())
            || piece.covers().stream().anyMatch(cover -> brushes(position, feet, cover));
    }

    private static boolean brushes(Vector3dc position, int feet, Vector3i cell) {
        return (cell.y == feet || cell.y == feet + 1) && Math.abs(cell.x + 0.5 - position.x()) < GIRTH
            && Math.abs(cell.z + 0.5 - position.z()) < GIRTH;
    }

    private static boolean clears(Step stand, Piece piece) {
        return !inside(stand, piece.cell()) && piece.covers().stream().noneMatch(cover -> inside(stand, cover));
    }

    private static boolean inside(Step stand, Vector3i cell) {
        return cell.x == stand.x() && cell.z == stand.z() && (cell.y == stand.y() || cell.y == stand.y() + 1);
    }

    private boolean free(Step stand, Foreman.Job job) {
        tried = job;
        for (int y = stand.y(); ; y--) {
            List<Step> exit = exits.nearest(stand.x(), y, stand.z(), this::outside);
            if (exit != null && exit.stream().noneMatch(step -> hampers(job.piece(), step))) {
                return true;
            }
            paths.renew();
            if (paths.nearest(stand.x(), y, stand.z(), this::outside) != null) {
                return true;
            }
            if (!props.contains(new Vector3i(stand.x(), y - 1, stand.z()))) {
                return false;
            }
        }
    }

    private boolean outside(Step step) {
        return !box.over(step.x(), step.z(), 1);
    }

    private static boolean hampers(Piece piece, Step step) {
        return hampers(piece.cell(), step) || piece.covers().stream().anyMatch(cover -> hampers(cover, step));
    }

    private static boolean hampers(Vector3i cell, Step step) {
        return Math.abs(cell.x - step.x()) <= DETOUR && Math.abs(cell.z - step.z()) <= DETOUR
            && cell.y >= step.y() - DETOUR && cell.y <= step.y() + DETOUR + 1;
    }

    private Terrain.Cell foreseen(int x, int y, int z) {
        Piece piece = tried.piece();
        if (covers(piece.cell(), x, y, z) || piece.covers().stream().anyMatch(cover -> covers(cover, x, y, z))) {
            return piece.door() ? Terrain.Cell.DOOR : Terrain.Cell.SOLID;
        }
        return terrain.at(x, y, z);
    }

    private static boolean covers(Vector3i cell, int x, int y, int z) {
        return cell.x == x && cell.y == y && cell.z == z;
    }
}
