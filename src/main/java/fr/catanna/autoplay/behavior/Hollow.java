package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import org.joml.Vector3i;

final class Hollow {
    private static final float COLLECT_SECONDS = 8;

    private final Burrow burrow;
    private Vector3i cell;
    private int burden;
    private float spent;

    Hollow(Burrow burrow) {
        this.burrow = burrow;
    }

    void dig(Self self, Vector3i emptied) {
        cell = emptied;
        burden = Satchel.weigh(self);
        spent = 0;
        burrow.drop();
    }

    boolean open() {
        return cell != null;
    }

    void close() {
        cell = null;
    }

    boolean collects(float delta, Self self) {
        spent += delta;
        return Satchel.weigh(self) == burden && spent <= COLLECT_SECONDS
            && (burrow.active() || burrow.into(self, cell))
            && burrow.advance(delta, self) == Navigation.Progress.MOVING;
    }
}
