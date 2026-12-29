package fr.catanna.autoplay.combat;

import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import java.util.OptionalDouble;
import org.joml.Vector2d;
import org.joml.Vector3dc;

public final class Duel {
    private static final double CHEST_HEIGHT = 0.8;
    private static final double STEERING_RANGE = 7;
    private static final double HUGGING_RANGE = 4;
    private static final double INSIDE = 0.35;
    private static final double CLOSEST = 1.6;
    private static final double SLACK = 0.25;
    private static final double ELBOW_ROOM = 0.6;

    private final Navigation legs;
    private final Awareness threats;
    private final Combat weapons;
    private final Triage triage = new Triage();
    private final Standoff standoff = new Standoff();
    private final Huddle huddle = new Huddle();
    private final Pursuit pursuit;
    private final Kite kite;
    private final Haven haven;
    private final Ebb ebb;
    private Foe rival;
    private boolean outmatched;
    private final Account account;
    private double girth = Sweep.BODY;

    public Duel(Navigation legs, Awareness threats, Combat weapons) {
        this.legs = legs;
        this.threats = threats;
        this.weapons = weapons;
        pursuit = new Pursuit(legs, threats, weapons);
        kite = new Kite(legs, weapons);
        haven = new Haven(legs);
        ebb = new Ebb(legs, threats);
        account = new Account(weapons);
    }

    public void reset() {
        rival = null;
        outmatched = false;
        triage.reset();
        account.close();
        pursuit.reset();
        standoff.reset();
        huddle.reset();
        haven.reset();
        ebb.reset();
    }

    public String tell(List<Foe> foes) {
        return triage.tell(foes);
    }

    public int wounds() {
        return triage.wounds();
    }

    public boolean outmatched() {
        return outmatched;
    }

    public Foe rival() {
        return rival;
    }

    public void fight(float delta, Self self, List<Foe> foes) {
        fight(delta, self, foes, null);
    }

    public void fight(float delta, Self self, List<Foe> foes, Strategy.Plan plan) {
        Foe next = triage.pick(delta, foes, plan == null ? rival : plan.target(), weapons.damagePerSecond(self));
        if (next == null) {
            rival = foes.getFirst();
            outmatched = Triage.pressed(foes);
            if (!outmatched) {
                foes.forEach(threats::shun);
            }
            legs.stop();
            return;
        }
        rival = next;
        pursuit.tick(delta);
        Vector3dc place = threats.locate(self, rival);
        double distance = place.distance(self.position());
        Combat.Defense defense = weapons.defend(delta, self, legs.terrain(), foes);
        if (defense != Combat.Defense.NONE) {
            legs.stop();
            face(self, weapons.assailant() == null ? place : weapons.assailant());
            if (defense == Combat.Defense.GUARDING) {
                legs.rest(self);
            }
            return;
        }
        if (!weapons.committed() && !weapons.dashing() && plan != null
            && plan.manner() == Strategy.Manner.SHELTER && haven.shelter(delta, self, foes)) {
            account.turn(rival, "cover");
            face(self, place);
            return;
        }
        boolean visible = sees(self, place);
        if (visible && clear(foes, distance) && kite.act(delta, self, rival, place, distance)) {
            account.turn(rival, "kite");
            face(self, place);
            return;
        }
        girth = Girth.of(self, rival.ref());
        double reach = weapons.reach(self) + girth;
        Vector2d aside = weapons.weaving();
        boolean aloft = distance > reach && Perch.aloft(legs.terrain(), self.position(), place);
        boolean charging = plan != null && plan.manner() == Strategy.Manner.CHARGE && !aloft && !pursuit.cornered();
        if (visible && !charging && clear(foes, distance)
            && (plan != null || pursuit.cornered() || aloft || !rival.bite().ranged() || weapons.outshoots(self, rival, distance))
            && weapons.shoot(delta, self, legs.terrain(), rival, distance, pursuit.cornered())) {
            account.turn(rival, "bow");
            ebb.reset();
            triage.engaged(rival);
            standoff.reset();
            legs.stop();
            if (aside == null) {
                legs.rest(self);
            } else {
                legs.strafe(delta, self, aside.x, aside.y, Weave.DRAWN_SHARE);
            }
            return;
        }
        if (aside != null && !standoff.sways(delta, self.position())) {
            account.turn(rival, "weave");
            Vector2d way = distance > reach ? Weave.closing(legs.terrain(), self.position(), place, aside) : aside;
            slide(delta, self, place, way.x, way.y);
            return;
        }
        if (standoff.pointless(delta, self.position(), visible && distance <= reach) || aloft && !weapons.shoots(self)) {
            standoff.reset();
            legs.stop();
            threats.shun(rival);
            return;
        }
        OptionalDouble gap = huddle.leave(delta, bearings(self, foes), weapons.committed() || weapons.dashing());
        if (gap.isPresent()) {
            double dx = Math.sin(gap.getAsDouble());
            double dz = Math.cos(gap.getAsDouble());
            if (Sidestep.room(legs.terrain(), self.position(), dx, dz) > 1) {
                account.turn(rival, "ring");
                slide(delta, self, place, dx, dz);
                return;
            }
        }
        if (aloft) {
            legs.stop();
            face(self, place);
            legs.rest(self);
            return;
        }
        if (visible && plan != null && plan.manner() == Strategy.Manner.SKIRMISH && !weapons.committed() && !weapons.dashing()
            && ebb.yields(delta, rival, distance, reach)) {
            account.turn(rival, "yield");
            recede(delta, self, foes);
            return;
        }
        account.turn(rival, distance <= reach ? "hit" : visible ? "near" : "seek");
        if (visible && (weapons.committed() || distance <= reach)) {
            face(self, place);
            weapons.strike(delta, self, rival, foes);
        } else if (visible) {
            weapons.charge(self, rival, distance);
        }
        if (weapons.dashing()) {
            return;
        }
        step(delta, self, place, distance, visible, Math.max(girth + ELBOW_ROOM, spacing(reach, rival.bite().reach() + Sweep.BODY)));
    }

    private void slide(float delta, Self self, Vector3dc place, double dx, double dz) {
        legs.stop();
        face(self, place);
        legs.strafe(delta, self, dx, dz, 1);
    }

    private static double[] bearings(Self self, List<Foe> foes) {
        return foes.stream().filter(foe -> foe.hunting() && foe.distance() < Huddle.RANGE)
            .mapToDouble(foe -> Math.atan2(foe.position().x() - self.position().x(),
                foe.position().z() - self.position().z())).toArray();
    }

    public void recede(float delta, Self self, List<Foe> foes) {
        pursuit.reroute();
        ebb.recede(delta, self, foes);
    }

    private boolean clear(List<Foe> foes, double distance) {
        return foes.stream().noneMatch(foe -> foe.hunting()
            && (foe.distance() < Math.min(distance, Archery.NEAREST) - 1
                || foe.ref() != rival.ref() && foe.rushes() && foe.distance() < Archery.RUSHED));
    }

    static double spacing(double ownReach, double foeReach) {
        return Math.max(CLOSEST, Math.min(ownReach - INSIDE, foeReach + INSIDE));
    }

    private void step(float delta, Self self, Vector3dc place, double distance, boolean visible, double ideal) {
        double dx = place.x() - self.position().x();
        double dz = place.z() - self.position().z();
        double flat = Math.max(Math.hypot(dx, dz), 1e-6);
        boolean level = Math.abs(place.y() - self.position().y()) < 1.2;
        if (visible && level && distance < (rival.bite().shot() == null ? STEERING_RANGE : HUGGING_RANGE)) {
            legs.stop();
            face(self, place);
            if (distance > ideal + SLACK && Sidestep.room(legs.terrain(), self.position(), dx / flat, dz / flat) > 0) {
                legs.sidle(delta, self, dx, dz);
                return;
            }
            if (distance < ideal - SLACK
                && Sidestep.room(legs.terrain(), self.position(), -dx / flat, -dz / flat) > 1) {
                legs.sidle(delta, self, -dx, -dz);
                return;
            }
            if (distance <= ideal + SLACK) {
                legs.rest(self);
                return;
            }
        }
        if (!pursuit.chase(delta, self, rival, place, girth)) {
            face(self, place);
            legs.rest(self);
        }
    }

    private void face(Self self, Vector3dc place) {
        legs.face(self, place.x(), place.y() + CHEST_HEIGHT, place.z());
    }

    private boolean sees(Self self, Vector3dc place) {
        return legs.terrain().visible(self.position().x(), self.position().y() + Self.EYE_HEIGHT,
            self.position().z(), (int) Math.floor(place.x()), (int) Math.floor(place.y() + CHEST_HEIGHT),
            (int) Math.floor(place.z()));
    }
}
