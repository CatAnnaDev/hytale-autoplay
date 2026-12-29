package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.combat.Duel;
import fr.catanna.autoplay.combat.Foe;
import fr.catanna.autoplay.combat.Haven;
import fr.catanna.autoplay.combat.Instinct;
import fr.catanna.autoplay.combat.Strategy;
import fr.catanna.autoplay.combat.Prowess;
import fr.catanna.autoplay.motion.PathFinder;
import fr.catanna.autoplay.world.Self;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3dc;

final class Survival implements Behavior {
    private static final float DRESS_SECONDS = 1;
    private static final double REFUGE_RANGE = 25;
    private static final double COVER_RANGE = 12;
    private static final float ROUTE_SECONDS = 0.6f;
    private static final float RUN_SECONDS = 4;
    private static final float STAND_SECONDS = 12;
    private static final float RETREAT_SECONDS = 8;
    private static final float RESOLUTE_SECONDS = 20;
    private static final long RESOLVE_AGAIN_NANOS = 120_000_000_000L;
    private static final double WOUNDED = 0.45;
    private static final double DYING = 0.25;
    private static final long RETURN_NANOS = 30_000_000_000L;
    private static final double CAUGHT_RANGE = 3;
    private static final double SIP_SECONDS = 5;
    private static final double SIP_RANGE = 6;
    private static final double SIPPING_RANGE = 3.5;

    private final Kit kit;
    private final Prowess prowess;
    private final Duel duel;
    private final Dram dram;
    private final Counsel counsel;
    private Instinct.Stance stance = Instinct.Stance.CALM;
    private float untilRoute;
    private float untilDressed;
    private float running;
    private float braving;
    private float retreating;
    private float resolute;
    private long resolvedAt = System.nanoTime() - RESOLVE_AGAIN_NANOS;
    private boolean sipping;
    private String focused = "";
    private long fledAt = System.nanoTime() - RETURN_NANOS;

    Survival(Kit kit, Prowess prowess) {
        this.kit = kit;
        this.prowess = prowess;
        duel = new Duel(kit.legs(), kit.threats(), kit.weapons());
        dram = new Dram(kit);
        counsel = new Counsel(kit, prowess);
    }

    @Override
    public boolean act(float delta, Self self) {
        List<Foe> foes = kit.threats().watch(delta, self);
        running -= delta;
        braving -= delta;
        retreating -= delta;
        resolute = kit.threats().vigor(self) < WOUNDED ? 0 : resolute - delta;
        untilDressed -= delta;
        if (untilDressed <= 0 && kit.hands() != null) {
            untilDressed = DRESS_SECONDS;
            kit.hands().dress(self);
        }
        Strategy.Plan plan = counsel.ponder(delta, self, foes);
        Instinct.Stance next = stance(plan);
        if (stance == Instinct.Stance.FLEE && next == Instinct.Stance.CALM && running > 0 && !foes.isEmpty()) {
            next = Instinct.Stance.FLEE;
        }
        if (next != stance && next != Instinct.Stance.CALM && stance != Instinct.Stance.CALM && running > 0
            && !urgent(self, next, foes)) {
            next = stance;
        }
        if (next == Instinct.Stance.FLEE && (braving > 0 || resolute > 0)) {
            next = Instinct.Stance.FIGHT;
        }
        if (retreating > 0 && !foes.isEmpty()) {
            next = Instinct.Stance.FLEE;
        }
        if (next != stance) {
            change(self, next, foes);
        }
        if (stance == Instinct.Stance.CALM) {
            return false;
        }
        untilRoute -= delta;
        prowess.feel(delta, kit.threats().health(self), foes);
        boolean fleeing = stance == Instinct.Stance.FLEE;
        boolean drinking = !sipping && dram.sip(delta, self, dram.scene(self, foes, fleeing));
        if (!drinking && sip(delta, self, foes)) {
            return true;
        }
        if (drinking && !fleeing) {
            duel.recede(delta, self, foes);
        } else if (fleeing) {
            kit.weapons().lower(self);
            kit.marker().entity(self, foes.getFirst().ref(), true);
            flee(delta, self, foes);
        } else {
            List<Foe> lured = plan != null && plan.manner() == Strategy.Manner.SHELTER
                ? Haven.lured(kit.legs().terrain(), self.position(), foes) : foes;
            duel.fight(delta, self, lured.isEmpty() ? foes : lured, plan);
            kit.marker().entity(self, duel.rival().ref(), true);
            announce(self, foes, plan);
            if (duel.outmatched()) {
                duel.reset();
                braving = 0;
                resolute = 0;
                retreating = RETREAT_SECONDS;
                kit.voice().say(self, "Cible hors d'atteinte, se met a couvert");
            }
        }
        return true;
    }

    @Override
    public int progress() {
        return duel.wounds();
    }

    @Override
    public boolean resolve(Self self) {
        long now = System.nanoTime();
        if (now - resolvedAt < RESOLVE_AGAIN_NANOS || kit.threats().vigor(self) < WOUNDED) {
            return false;
        }
        resolvedAt = now;
        resolute = RESOLUTE_SECONDS;
        return true;
    }

    @Override
    public boolean essential() {
        return true;
    }

    @Override
    public void mourn() {
        prowess.defeat();
        kit.voice().note("Autoplay lost a fight | " + kit.weapons().tell());
    }

    @Override
    public void interrupt() {
        stance = Instinct.Stance.CALM;
        sipping = false;
        dram.forget();
        counsel.forget();
        duel.reset();
        prowess.conclude();
        kit.threats().forget();
    }

    private static Instinct.Stance stance(Strategy.Plan plan) {
        return plan == null ? Instinct.Stance.CALM
            : plan.manner() == Strategy.Manner.RETREAT ? Instinct.Stance.FLEE : Instinct.Stance.FIGHT;
    }

    private boolean urgent(Self self, Instinct.Stance next, List<Foe> foes) {
        return next == Instinct.Stance.FLEE ? kit.threats().vigor(self) < DYING
            : foes.stream().anyMatch(foe -> foe.hunting() && foe.distance() < CAUGHT_RANGE);
    }

    private void change(Self self, Instinct.Stance next, List<Foe> foes) {
        stance = next;
        untilRoute = 0;
        running = RUN_SECONDS;
        kit.legs().stop();
        kit.weapons().lower(self);
        if (next == Instinct.Stance.FLEE) {
            if (System.nanoTime() - fledAt < RETURN_NANOS) {
                kit.threats().mourn(foes.getFirst().position());
            }
            fledAt = System.nanoTime();
            kit.legs().avoidHeading();
        }
        if (next == Instinct.Stance.CALM) {
            sipping = false;
            duel.reset();
            String verdict = prowess.conclude();
            if (!verdict.isEmpty()) {
                kit.voice().note("Autoplay fight over: " + verdict + " | " + kit.weapons().tell());
            }
        } else {
            kit.voice().say(self, (next == Instinct.Stance.FLEE ? "Fuit " : "Combat ")
                + Names.pretty(foes.getFirst().name()));
        }
        kit.voice().note("Autoplay stance %s%s, health %.0f, %d foes, %.0f dps, share %.2f".formatted(next, foes.isEmpty() ? ""
            : " %s %s at %.0f m".formatted(foes.getFirst().name(), foes.getFirst().bite().tell(foes.getFirst().distance()),
                foes.getFirst().distance()), kit.threats().health(self), foes.size(),
            kit.weapons().damagePerSecond(self), prowess.share()));
    }

    private boolean sip(float delta, Self self, List<Foe> foes) {
        double nearest = Double.POSITIVE_INFINITY;
        for (Foe foe : foes) {
            nearest = Math.min(nearest, !foe.hunting() ? Double.POSITIVE_INFINITY
                : foe.bite().ranged() && !Haven.hidden(kit.legs().terrain(), self.position(), List.of(foe.position())) ? 0 : kit.threats().locate(self, foe).distance(self.position()));
        }
        sipping = kit.threats().prospect(self, SIP_SECONDS) < WOUNDED && nearest > (sipping ? SIPPING_RANGE : SIP_RANGE)
            && !kit.weapons().committed() && kit.hands().eat(delta, self);
        if (sipping) {
            kit.legs().stop();
        }
        return sipping;
    }

    private void announce(Self self, List<Foe> foes, Strategy.Plan plan) {
        String focus = Names.pretty(duel.rival().name()) + " : " + (plan == null ? "finit" : plan.manner().label()) + duel.tell(foes);
        if (!focus.equals(focused)) {
            focused = focus;
            kit.voice().say(self, "Vise " + focus);
        }
    }

    private void flee(float delta, Self self, List<Foe> foes) {
        if (untilRoute <= 0) {
            untilRoute = ROUTE_SECONDS;
            List<Vector3dc> shooters = Haven.shooters(foes);
            double range = shooters.isEmpty() ? REFUGE_RANGE : COVER_RANGE;
            boolean refuge = kit.legs().reach(self.position(), step -> shelters(step, shooters, range));
            if (!refuge) {
                braving = STAND_SECONDS;
                retreating = 0;
            }
        }
        kit.legs().go(delta, self);
    }

    private boolean shelters(PathFinder.Step step, List<Vector3dc> shooters, double range) {
        Vector3d spot = new Vector3d(step.x() + 0.5, step.y(), step.z() + 0.5);
        return !kit.threats().near(spot, range) && Haven.hidden(kit.legs().terrain(), spot, shooters);
    }
}
