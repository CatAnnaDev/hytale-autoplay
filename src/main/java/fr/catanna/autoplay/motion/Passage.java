package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Terrain;
import fr.catanna.autoplay.world.Terrain.Cell;
import org.joml.Vector3i;

public record Passage(Kind kind, Vector3i cell) {
    public enum Kind { FREE, DIG, BRIDGE, RAISE, BROKEN }

    static final Passage FREE = new Passage(Kind.FREE, null);
    static final Passage BROKEN = new Passage(Kind.BROKEN, null);

    static Passage inspect(Terrain terrain, PathFinder.Step from, PathFinder.Step to) {
        int rise = to.y() - from.y();
        int stride = Math.abs(to.x() - from.x()) + Math.abs(to.z() - from.z());
        if (stride > 1 || Math.abs(rise) > 1) {
            return terrain.standable(to.x(), to.y(), to.z()) ? FREE : BROKEN;
        }
        if (stride == 1 && rise == 0 && terrain.standable(to.x(), to.y(), to.z())) {
            return FREE;
        }
        if (stride == 0) {
            return lift(terrain, from);
        }
        int column = rise > 0 ? from.x() : to.x();
        int row = rise > 0 ? from.z() : to.z();
        Passage roof = rise == 0 ? FREE : cell(terrain, column, Math.max(from.y(), to.y()) + 1, row);
        Passage head = roof == FREE ? cell(terrain, to.x(), to.y() + 1, to.z()) : roof;
        Passage feet = head == FREE ? cell(terrain, to.x(), to.y(), to.z()) : head;
        return feet == FREE ? footing(terrain, to, rise) : feet;
    }

    private static Passage lift(Terrain terrain, PathFinder.Step from) {
        if (terrain.at(from.x(), from.y(), from.z()).solid()) {
            return FREE;
        }
        Passage roof = cell(terrain, from.x(), from.y() + 2, from.z());
        return roof == FREE ? new Passage(Kind.RAISE, new Vector3i(from.x(), from.y(), from.z())) : roof;
    }

    private static Passage footing(Terrain terrain, PathFinder.Step to, int rise) {
        Cell floor = terrain.at(to.x(), to.y() - 1, to.z());
        if (floor == Cell.SOLID || terrain.at(to.x(), to.y(), to.z()) == Cell.WATER) {
            return FREE;
        }
        return rise >= 0 && (floor == Cell.OPEN || floor == Cell.WATER)
            ? new Passage(Kind.BRIDGE, new Vector3i(to.x(), to.y() - 1, to.z())) : BROKEN;
    }

    private static Passage cell(Terrain terrain, int x, int y, int z) {
        Cell cell = terrain.at(x, y, z);
        return cell == Cell.DANGER ? BROKEN
            : cell.solid() ? new Passage(Kind.DIG, new Vector3i(x, y, z)) : FREE;
    }
}
