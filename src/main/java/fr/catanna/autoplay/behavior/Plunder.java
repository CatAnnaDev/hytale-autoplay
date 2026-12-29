package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.items.Coffers;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Lease;
import fr.catanna.autoplay.world.Self;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.joml.Vector3d;
import org.joml.Vector3i;

final class Plunder implements Behavior {
    private static final List<MaterialQuantity> TROPHIES = List.of(
        new MaterialQuantity("Ingredient_Voidheart", null, null, 1, null),
        new MaterialQuantity(Coffers.KEY, null, null, 1, null));
    private static final double SIGHT = 40;
    private static final double BULK = 1;
    private static final double SIEGE_SECONDS = 260;
    private static final float THINK_SECONDS = 1;
    private static final float HANDLE_SECONDS = 0.35f;
    private static final int MAX_PULLS = 3;

    private final Kit kit;
    private final Hunt hunt;
    private final Caution caution;
    private final Coffers coffers;
    private final Trial trial;
    private final Errand errand;
    private final Poise poise;
    private final Set<Vector3i> known = new HashSet<>();
    private Vector3i target;
    private int pulls;
    private float untilThought;

    Plunder(Kit kit, Hunt hunt, Caution caution, Trial trial) {
        this.trial = trial;
        this.kit = kit;
        this.hunt = hunt;
        this.caution = caution;
        coffers = new Coffers(kit.legs().terrain(), kit.blocks());
        errand = new Errand(kit, BULK);
        poise = new Poise(kit, HANDLE_SECONDS);
    }

    @Override
    public boolean act(float delta, Self self) {
        untilThought -= delta;
        if (target != null) {
            return unlock(delta, self);
        }
        if (hunt.act(delta, self)) {
            return true;
        }
        if (untilThought > 0 || !self.settled()) {
            return false;
        }
        untilThought = THINK_SECONDS;
        note(self);
        return approach(self) || pursue(self);
    }

    @Override
    public void interrupt() {
        hunt.interrupt();
        target = null;
    }

    private void note(Self self) {
        for (Vector3i place : coffers.known(self, SIGHT)) {
            if (known.add(place)) {
                kit.voice().note("Autoplay knows a locked coffer at %d %d %d".formatted(place.x, place.y, place.z));
            }
        }
    }

    private boolean approach(Self self) {
        if (!Coffers.unlockable(self) || !Heal.fit(kit, self) || Lease.remaining(self) < SIEGE_SECONDS) {
            return false;
        }
        known.removeIf(place -> coffers.state(place) == Coffers.State.GONE
            && self.position().distance(place.x, place.y, place.z) < SIGHT);
        for (Vector3i place : known.stream().sorted(Comparator.comparingDouble(
            place -> self.position().distance(place.x, place.y, place.z))).toList()) {
            if (caution.clear(self, new Vector3d(place)) && errand.begin(self, place)) {
                target = place;
                pulls = 0;
                poise.reset();
                kit.voice().say(self, "Va ouvrir le coffre gobelin");
                return true;
            }
        }
        return false;
    }

    private boolean pursue(Self self) {
        if (!kit.shared().almanac().isDone()) {
            return false;
        }
        for (MaterialQuantity trophy : TROPHIES) {
            if (hunt.begin(self, kit.shared().almanac().join().spoils(), trophy)) {
                kit.voice().say(self, "Chasse au Voidheart");
                return true;
            }
        }
        return false;
    }

    private boolean unlock(float delta, Self self) {
        if (coffers.state(target) == Coffers.State.ACTIVE) {
            kit.voice().say(self, "Coffre ouvert, tient les vagues");
            kit.weapons().ready(self);
            known.remove(target);
            trial.begin(target);
            target = null;
            return true;
        }
        Navigation.Progress progress = errand.advance(delta, self);
        if (progress == Navigation.Progress.STUCK || progress == Navigation.Progress.SHUT || pulls > MAX_PULLS) {
            kit.voice().say(self, "Coffre gobelin hors d'atteinte");
            known.remove(target);
            target = null;
            return false;
        }
        if (progress == Navigation.Progress.ARRIVED && poise.ready(delta, self, target, true)) {
            pulls++;
            coffers.unlock(self, target);
        }
        return true;
    }
}
