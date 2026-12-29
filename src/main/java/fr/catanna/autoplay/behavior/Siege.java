package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.combat.Duel;
import fr.catanna.autoplay.combat.Foe;
import fr.catanna.autoplay.combat.Phase;
import fr.catanna.autoplay.combat.Tactic;
import fr.catanna.autoplay.combat.Titan;
import fr.catanna.autoplay.combat.Titans;
import fr.catanna.autoplay.items.Quiver;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayList;
import java.util.List;

final class Siege implements Behavior {
    private static final double ESCORT_RANGE = 5;
    private static final double ENGAGED = 30;
    private static final double LEVEL = 8;

    private final Kit kit;
    private final Scavenge scavenge;
    private final Titans titans = new Titans();
    private final Duel duel;
    private Phase phase;
    private boolean won;

    Siege(Kit kit, Scavenge scavenge) {
        this.kit = kit;
        this.scavenge = scavenge;
        duel = new Duel(kit.legs(), kit.threats(), kit.weapons());
    }

    boolean won() {
        return won;
    }

    @Override
    public boolean act(float delta, Self self) {
        Titan titan = titans.watch(delta, self);
        if (titan == null || titan.foe().distance() > ENGAGED
            || Math.abs(titan.foe().position().y() - self.position().y()) > LEVEL) {
            return false;
        }
        if (titan.fallen()) {
            conclude(self, titan);
            return false;
        }
        if (titan.phase() != phase) {
            phase = titan.phase();
            kit.legs().stop();
            duel.reset();
            kit.voice().say(self, "Combat de boss : " + phase.title());
            kit.voice().note("Autoplay boss %s, %.0f of %.0f health, own %.0f".formatted(titan.foe().name(),
                titan.foe().health(), titan.foe().maxHealth(), kit.threats().health(self)));
        }
        kit.marker().entity(self, titan.foe().ref(), true);
        Tactic.Order order = Tactic.choose(titan, self.position(), Quiver.ready(self), kit.threats().vigor(self));
        switch (order.move()) {
            case DUEL -> duel.fight(delta, self, rivals(delta, self, titan.foe()));
            case SHOOT -> shoot(delta, self, titan.foe());
            case STEER -> steer(delta, self, titan.foe(), order);
            case REST -> rest(delta, self, titan.foe());
        }
        return true;
    }

    @Override
    public boolean essential() {
        return true;
    }

    @Override
    public boolean patient() {
        return phase != null;
    }

    @Override
    public void interrupt() {
        phase = null;
        duel.reset();
    }

    private void conclude(Self self, Titan titan) {
        if (phase == null) {
            return;
        }
        won |= phase.gobliterator();
        kit.voice().say(self, phase.gobliterator() ? "Gobliterator vaincu" : "Maitre des festins vaincu");
        scavenge.expect(self, titan.foe());
        interrupt();
    }

    private List<Foe> rivals(float delta, Self self, Foe boss) {
        List<Foe> escort = new ArrayList<>();
        for (Foe foe : kit.threats().watch(delta, self)) {
            if (foe.hunting() && foe.distance() < ESCORT_RANGE && Phase.of(foe.name()) == null) {
                escort.add(foe);
            }
        }
        return escort.isEmpty() ? List.of(boss) : escort;
    }

    private void shoot(float delta, Self self, Foe boss) {
        kit.legs().stop();
        if (kit.weapons().shoot(delta, self, kit.legs().terrain(), boss, boss.distance(), false)) {
            kit.legs().rest(self);
        } else {
            duel.fight(delta, self, List.of(boss));
        }
    }

    private void steer(float delta, Self self, Foe boss, Tactic.Order order) {
        kit.legs().stop();
        kit.weapons().lower(self);
        double dx = order.x() - self.position().x();
        double dz = order.z() - self.position().z();
        kit.legs().face(self, self.position().x() + dx, self.position().y() + Self.EYE_HEIGHT,
            self.position().z() + dz);
        if (Math.hypot(dx, dz) < 0.5) {
            rest(delta, self, boss);
            return;
        }
        kit.legs().sidle(delta, self, dx, dz);
    }

    private void rest(float delta, Self self, Foe boss) {
        if (!Heal.fit(kit, self) && kit.hands().eat(delta, self)) {
            return;
        }
        kit.legs().face(self, boss.position().x(), boss.position().y() + 1, boss.position().z());
        kit.legs().rest(self);
    }
}
