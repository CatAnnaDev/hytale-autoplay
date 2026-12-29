package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.combat.Guard;
import fr.catanna.autoplay.world.Condition;
import fr.catanna.autoplay.world.Self;

final class Daze implements Behavior {
    private final Kit kit;

    Daze(Kit kit) {
        this.kit = kit;
    }

    @Override
    public boolean act(float delta, Self self) {
        if (!Condition.of(self).stunned()) {
            return false;
        }
        Guard.drop(self.commands(), self.ref());
        kit.legs().rest(self);
        return true;
    }

    @Override
    public boolean essential() {
        return true;
    }

    @Override
    public boolean brief() {
        return true;
    }
}
