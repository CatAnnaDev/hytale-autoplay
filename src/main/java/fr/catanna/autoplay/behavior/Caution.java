package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.combat.Foe;
import fr.catanna.autoplay.combat.Instinct;
import fr.catanna.autoplay.combat.Prey;
import fr.catanna.autoplay.combat.Prowess;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3dc;

final class Caution {
    private static final double PACK_RANGE = 12;

    private final Kit kit;
    private final Prowess prowess;
    private final Dread dread;

    Caution(Kit kit, Prowess prowess, Dread dread) {
        this.kit = kit;
        this.prowess = prowess;
        this.dread = dread;
    }

    boolean accepts(Self self, Prey target, Vector3dc place) {
        if (safe(self, target, place)) {
            return true;
        }
        dread.learn(target.foe().name());
        return false;
    }

    boolean clear(Self self, Vector3dc place) {
        return safe(self, null, place);
    }

    private boolean safe(Self self, Prey target, Vector3dc place) {
        if (kit.threats().near(place, 0)) {
            return false;
        }
        List<Foe> pack = new ArrayList<>();
        if (target != null && target.armed()) {
            pack.add(target.foe());
        }
        for (Foe foe : kit.threats().watch(0, self)) {
            if ((target == null || foe.ref() != target.foe().ref()) && foe.position().distance(place) < PACK_RANGE) {
                pack.add(foe);
            }
        }
        return Instinct.winnable(
            kit.threats().health(self), kit.weapons().damagePerSecond(self), pack, prowess.share());
    }
}
