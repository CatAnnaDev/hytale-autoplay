package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.combat.Combat;
import fr.catanna.autoplay.combat.Foe;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import java.util.List;

final class FakeCombat implements Combat {
    int strikes;

    @Override
    public double damagePerSecond(Self self) {
        return 17;
    }

    @Override
    public double reach(Self self) {
        return REACH;
    }

    @Override
    public void ready(Self self) {}

    @Override
    public Defense defend(float delta, Self self, Terrain terrain, List<Foe> foes) {
        return Defense.NONE;
    }

    @Override
    public void lower(Self self) {}

    @Override
    public boolean charge(Self self, Foe foe, double distance) {
        return false;
    }

    @Override
    public void strike(float delta, Self self, Foe foe, List<Foe> foes) {
        strikes++;
    }

    @Override
    public boolean committed() {
        return false;
    }

    @Override
    public String tell() {
        return "";
    }

    @Override
    public boolean dashing() {
        return false;
    }
}
