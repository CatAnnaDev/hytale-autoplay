package fr.catanna.autoplay.combat;

import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatValue;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import com.hypixel.hytale.server.core.modules.entitystats.asset.EntityStatType;
import fr.catanna.autoplay.items.Belt;
import fr.catanna.autoplay.items.Blades;
import fr.catanna.autoplay.items.Style;
import fr.catanna.autoplay.items.Quiver;
import fr.catanna.autoplay.motion.Body;
import fr.catanna.autoplay.motion.Breath;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import org.joml.Vector2d;
import org.joml.Vector3dc;

public final class Weapons implements Combat {
    private static final double SWING_ARC = Math.toRadians(40);
    private static final double CHARGE_NEAR = 3.4;
    private static final double CHARGE_FAR = 7;
    private static final double WHIRL_RANGE = 3;
    private static final double SPARE_BREATH = 2;
    private static final double CROWD_RANGE = 5;
    private static final int CROWD = 2;
    private static final double WEAK = 0.45;
    private static final String ENERGY = "SignatureEnergy";

    private final Performance act;
    private final Guard guard = new Guard();
    private final Lookout lookout = new Lookout();
    private final Witness witness = new Witness();
    private final Archery archery;
    private float dodging;

    public Weapons(Body body) {
        act = new Performance(body);
        archery = new Archery(body);
    }

    @Override
    public double damagePerSecond(Self self) {
        return Blades.strength(blade(self));
    }

    @Override
    public double reach(Self self) {
        return Style.of(blade(self)).reach();
    }

    @Override
    public void ready(Self self) {
        archery.lower();
        InventoryComponent.Hotbar hotbar = hotbar(self);
        Belt.select(self, hotbar, best(hotbar));
    }

    @Override
    public boolean committed() {
        return act.running();
    }

    @Override
    public boolean dashing() {
        return act.dashing();
    }

    @Override
    public String tell() {
        return act.tell();
    }

    @Override
    public void note(String event) {
        act.note(event);
    }

    @Override
    public Defense defend(float delta, Self self, Terrain terrain, List<Foe> foes) {
        lookout.watch(delta, self, foes);
        witness.note(act, self, lookout, foes, dodging > 0);
        if (dodging > 0) {
            dodging -= delta;
            return Defense.DODGING;
        }
        Alarm worst = lookout.raise(self, terrain, foes,
            Weave.STRIDE * (archery.drawn() > 0 ? Weave.DRAWN_SHARE : 1), act.running());
        if (worst == null || interrupts(self, worst)) {
            guard.lower(self);
            return Defense.NONE;
        }
        boolean pressing = Reflex.dodgeNow(worst.seen(), worst.bite(), worst.distance());
        if (pressing && Sidestep.leap(self, terrain, worst.place())) {
            guard.lower(self);
            act.cancel();
            act.note("dodge");
            dodging = Sidestep.SECONDS;
            return Defense.DODGING;
        }
        if (act.running() || !Reflex.braces(worst.seen(), worst.bite(), worst.distance())
            || !pressing && Breath.left(stats(self)) >= Sidestep.COST && worst.left() >= 0) {
            return Defense.NONE;
        }
        ready(self);
        if (!guard.cover(delta, self, worst.seen(), worst.bite().force(worst.distance()), blade(self))) {
            return Defense.NONE;
        }
        return guard.parried() && shove(self, worst.foe(), foes) ? Defense.NONE : Defense.GUARDING;
    }

    @Override
    public void observe(Self self) {
        archery.judge(self);
    }

    @Override
    public void lower(Self self) {
        guard.lower(self);
    }

    @Override
    public boolean charge(Self self, Foe foe, double distance) {
        ItemStack held = blade(self);
        Moves moves = Moves.of(Style.of(held));
        if (act.running() || rushing(foe) || moves.opener() == null || !self.states().onGround || distance < CHARGE_NEAR
            || distance > CHARGE_FAR || Breath.left(stats(self)) < moves.openerBreath() + SPARE_BREATH
            || foe.health() <= Blades.strength(held)) {
            return false;
        }
        ready(self);
        act.begin(self, held, moves.opener());
        return true;
    }

    @Override
    public boolean shoot(float delta, Self self, Terrain terrain, Foe foe, double distance, boolean cornered) {
        boolean rushing = foe.hunting() && !foe.bite().ranged();
        if (act.running() || !self.states().onGround
            || !Archery.suits(distance, rushing, cornered, archery.drawn()) || !archery.shoot(delta, self, terrain, foe, rushing)) {
            return false;
        }
        if (archery.loosed() != null) {
            act.note("%s@%.0fm".formatted(archery.loosed(), distance));
        }
        return true;
    }

    @Override
    public boolean outshoots(Self self, Foe foe, double distance) {
        return archery.outshoots(self, foe, distance, damagePerSecond(self));
    }

    @Override
    public boolean shoots(Self self) {
        return Quiver.ready(self);
    }

    @Override
    public Vector3dc assailant() {
        return lookout.assailant();
    }

    @Override
    public Vector2d weaving() {
        return lookout.weaving();
    }

    private boolean rushing(Foe foe) {
        return foe.hunting() && !foe.bite().ranged() && !Reflex.spent(lookout.seen(foe), lookout.bite(foe));
    }

    @Override
    public void strike(float delta, Self self, Foe foe, List<Foe> foes) {
        if (act.play(delta, self, blade(self), foes)) {
            return;
        }
        if (!foe.ref().isValid() || !facing(self, foe)
            || Performance.place(self, foe).distance(self.position()) > reach(self) + Girth.of(self, foe.ref())) {
            return;
        }
        guard.lower(self);
        ready(self);
        ItemStack held = blade(self);
        Moves moves = Moves.of(Style.of(held));
        EntityStatValue energy = energy(self);
        if (moves.finisher() != null && energy != null && energy.getMax() > 0 && energy.get() >= energy.getMax()
            && self.states().onGround && Performance.place(self, foe).distance(self.position()) <= WHIRL_RANGE) {
            stats(self).setStatValue(energy.getIndex(), 0);
            act.begin(self, held, moves.finisher());
        } else {
            act.chain(self, held, moves);
        }
    }

    private boolean shove(Self self, Foe foe, List<Foe> foes) {
        long close = foes.stream().filter(other -> other.hunting() && other.distance() < CROWD_RANGE).count();
        if (close < CROWD && vigor(self) > WEAK || Breath.left(stats(self)) < Moves.SHOVE_BREATH
            || !facing(self, foe) || Performance.place(self, foe).distance(self.position()) > Moves.SHOVE_REACH) {
            return false;
        }
        guard.lower(self);
        stats(self).subtractStatValue(DefaultEntityStatTypes.getStamina(), Moves.SHOVE_BREATH);
        act.begin(self, blade(self), Moves.SHOVE);
        return true;
    }

    private static double vigor(Self self) {
        EntityStatValue health = stats(self).get(DefaultEntityStatTypes.getHealth());
        return health.get() / Math.max(1, health.getMax());
    }

    private boolean interrupts(Self self, Alarm alarm) {
        return !alarm.bite().flies(alarm.distance()) && act.untilBlow() < alarm.bite().windup() - alarm.seen()
            && Reflex.staggers(self, alarm.foe());
    }

    private static boolean facing(Self self, Foe foe) {
        return aligned(Performance.bearing(self, Performance.place(self, foe)), 0);
    }

    static boolean aligned(double wanted, double head) {
        return Math.abs(Math.IEEEremainder(wanted - head, 2 * Math.PI)) <= SWING_ARC;
    }

    private static EntityStatValue energy(Self self) {
        return stats(self).get(EntityStatType.getAssetMap().getIndex(ENERGY));
    }

    private static EntityStatMap stats(Self self) {
        return self.commands().getComponent(self.ref(), EntityStatMap.getComponentType());
    }

    private static InventoryComponent.Hotbar hotbar(Self self) {
        return self.commands().getComponent(self.ref(), InventoryComponent.Hotbar.getComponentType());
    }

    private static ItemStack blade(Self self) {
        return hotbar(self).getInventory().getItemStack(best(hotbar(self)));
    }

    private static short best(InventoryComponent.Hotbar hotbar) {
        return Belt.strongest(hotbar.getInventory(), (short) Math.max(0, hotbar.getActiveSlot()));
    }
}
