package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.world.Self;

final class Wander implements Behavior {
    private final Kit kit;

    Wander(Kit kit) {
        this.kit = kit;
    }

    @Override
    public boolean act(float delta, Self self) {
        if (kit.legs().arrived() && self.settled()) {
            kit.weapons().ready(self);
            kit.legs().roam(self.position());
        }
        switch (kit.legs().go(delta, self)) {
            case STUCK -> {
                kit.legs().avoidHeading();
                kit.legs().stop();
            }
            case SHUT -> kit.legs().stop();
            case MOVING, ARRIVED -> {}
        }
        return true;
    }

    @Override
    public boolean essential() {
        return true;
    }
}
