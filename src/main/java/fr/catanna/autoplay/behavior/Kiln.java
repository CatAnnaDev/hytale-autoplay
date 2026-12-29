package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.items.Formula;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.ToIntBiFunction;
import org.joml.Vector3dc;
import org.joml.Vector3i;

final class Kiln {
    record Firing(Vector3i site, Formula formula, int times, long readyAt) {}

    private static final double RANGE = 160;
    private static final double DEPTH = 16;
    private static final float VISIT_SECONDS = 150;

    private final List<Firing> firings = new ArrayList<>();
    private final Consumer<List<Firing>> keeper;

    Kiln(Consumer<List<Firing>> keeper) {
        this.keeper = keeper;
    }

    void fire(Vector3i site, Formula formula, int times, float seconds, long now) {
        firings.removeIf(firing -> firing.site.equals(site));
        firings.add(new Firing(site, formula, times, now + (long) (Math.min(seconds, VISIT_SECONDS) * 1e9)));
        keeper.accept(firings);
    }

    Firing take(Vector3dc from, long now) {
        return take(from, now, firing -> true);
    }

    Firing take(Vector3dc from, long now, Predicate<Firing> worthy) {
        for (Firing firing : firings) {
            Vector3i site = firing.site;
            if (now >= firing.readyAt && worthy.test(firing) && Math.abs(site.y - from.y()) <= DEPTH
                && near(firing, from)) {
                firings.remove(firing);
                keeper.accept(firings);
                return firing;
            }
        }
        return null;
    }

    void hasten(double seconds, long now) {
        firings.replaceAll(firing -> new Firing(firing.site, firing.formula, firing.times,
            Math.max(Math.min(now, firing.readyAt), firing.readyAt - (long) (seconds * 1e9))));
        keeper.accept(firings);
    }

    boolean cooks(Formula formula, Vector3dc from) {
        return formula != null && formula.smelts()
            && firings.stream().anyMatch(firing -> near(firing, from)
            && firing.formula.station().equals(formula.station()));
    }

    int pending(MaterialQuantity material, Vector3dc from, ToIntBiFunction<Vector3i, String> done) {
        return firings.stream().filter(firing -> near(firing, from)
                && firing.formula.output().equals(material.getItemId()))
            .mapToInt(firing -> Math.max(0, firing.times * firing.formula.quantity()
                - done.applyAsInt(firing.site, firing.formula.output()))).sum();
    }

    private static boolean near(Firing firing, Vector3dc from) {
        return from.distance(firing.site.x, firing.site.y, firing.site.z) <= RANGE;
    }

    boolean holds(Vector3i site) {
        return firings.stream().anyMatch(firing -> firing.site.equals(site));
    }
}
