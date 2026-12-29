package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.combat.Foe;
import fr.catanna.autoplay.combat.Haven;
import fr.catanna.autoplay.combat.Kite;
import fr.catanna.autoplay.combat.Prowess;
import fr.catanna.autoplay.combat.Siege;
import fr.catanna.autoplay.combat.Strategy;
import fr.catanna.autoplay.items.Quiver;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import java.util.List;

final class Counsel {
    private static final float PERIOD_SECONDS = 0.4f;
    private static final double AHEAD_SECONDS = 3;

    private final Kit kit;
    private final Prowess prowess;
    private final Siege siege = new Siege();
    private Strategy.Plan plan;
    private int counted;
    private float wait;

    Counsel(Kit kit, Prowess prowess) {
        this.kit = kit;
        this.prowess = prowess;
    }

    Strategy.Plan ponder(float delta, Self self, List<Foe> known) {
        Terrain terrain = kit.legs().terrain();
        List<Foe> foes = siege.engaged(delta, known,
            foe -> !Haven.hidden(terrain, self.position(), List.of(foe.position())));
        wait -= delta;
        if (wait > 0 && counted == foes.size()) {
            return plan;
        }
        wait = PERIOD_SECONDS;
        counted = foes.size();
        Strategy.Means means = means(self, foes);
        Strategy.Plan next = foes.stream().noneMatch(Foe::hunting) ? null
            : Strategy.choose(means, Kite.eased(foes, kit.weapons().shoots(self)), plan);
        if (next != null && (plan == null || plan.manner() != next.manner() || plan.target().ref() != next.target().ref())) {
            kit.voice().note("Autoplay plans %s on %s among %d, expects to lose %.0f of %.0f%s, %.0f in arrows".formatted(next.manner(),
                next.target().name(), counted, next.harm(), kit.threats().health(self), next.wins() ? "" : ", loses", means.volley()));
        }
        plan = next;
        return plan;
    }

    void forget() {
        plan = null;
        wait = 0;
    }

    private Strategy.Means means(Self self, List<Foe> foes) {
        boolean shoots = kit.weapons().shoots(self);
        return new Strategy.Means(kit.threats().foreseen(self, AHEAD_SECONDS), kit.weapons().damagePerSecond(self),
            kit.weapons().reach(self), shoots ? Quiver.perSecond(self) : 0, shoots ? Quiver.volley(self) : 0, prowess.share(), kit.threats().pace(self),
            Haven.near(kit.legs().terrain(), self.position(), foes), Siege.front(kit.legs().terrain(), self.position()));
    }
}
