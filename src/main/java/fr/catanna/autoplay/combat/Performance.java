package fr.catanna.autoplay.combat;

import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.protocol.ChangeVelocityType;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import com.hypixel.hytale.server.core.modules.entitystats.asset.EntityStatType;
import fr.catanna.autoplay.motion.Body;
import fr.catanna.autoplay.world.Self;
import java.util.List;
import org.joml.Vector3dc;

final class Performance {
    private static final long LAPSE_NANOS = 250_000_000L;
    private static final long DASH_NANOS = 350_000_000L;
    private static final float FLIGHT_SECONDS = 1.5f;
    private static final double NANOS = 1e-9;
    private static final int JOURNAL_LENGTH = 4000;

    private final Body body;
    private final StringBuilder journal = new StringBuilder();
    private Flourish current;
    private Moves latest;
    private float clock;
    private int beat;
    private int combo;
    private long dashUntil = System.nanoTime();
    private long touchedAt = System.nanoTime();
    private long finishedAt = System.nanoTime();

    Performance(Body body) {
        this.body = body;
    }

    boolean running() {
        return current != null && System.nanoTime() - touchedAt <= LAPSE_NANOS;
    }

    boolean dashing() {
        return System.nanoTime() - dashUntil < 0
            || running() && current.landing() != null && clock >= current.seconds();
    }

    double untilBlow() {
        if (running()) {
            for (Flourish.Beat next : current.beats().subList(beat, current.beats().size())) {
                if (next.blow() != null) {
                    return next.at() - clock;
                }
            }
        }
        return Double.POSITIVE_INFINITY;
    }

    void note(String event) {
        if (journal.length() < JOURNAL_LENGTH) {
            journal.append(journal.isEmpty() ? "" : " ").append(event);
        }
    }

    String tell() {
        String story = journal.toString();
        journal.setLength(0);
        return story;
    }

    void cancel() {
        current = null;
    }

    void begin(Self self, ItemStack held, Flourish flourish) {
        current = flourish;
        clock = 0;
        beat = 0;
        touchedAt = System.nanoTime();
        body.act(self, held, flourish.opening());
    }

    void chain(Self self, ItemStack held, Moves moves) {
        if (moves != latest || (System.nanoTime() - finishedAt) * NANOS > moves.memory()) {
            combo = 0;
        }
        latest = moves;
        begin(self, held, moves.combo().get(combo % moves.combo().size()));
    }

    boolean play(float delta, Self self, ItemStack held, List<Foe> foes) {
        if (System.nanoTime() - touchedAt > LAPSE_NANOS) {
            current = null;
        }
        if (current == null) {
            return false;
        }
        touchedAt = System.nanoTime();
        advance(delta, self, held, foes);
        return true;
    }

    private void advance(float delta, Self self, ItemStack held, List<Foe> foes) {
        clock += delta;
        while (beat < current.beats().size() && clock >= current.beats().get(beat).at()) {
            Flourish.Beat due = current.beats().get(beat++);
            if (due.pose() != null) {
                body.act(self, held, due.pose());
            }
            if (due.leap() != null) {
                dash(self, due.leap());
            }
            if (due.blow() != null) {
                sweep(self, foes, held, due);
            }
        }
        if (clock < current.seconds()) {
            return;
        }
        if (current.landing() != null) {
            if (self.states().onGround || clock > FLIGHT_SECONDS || touches(self, foes, current.landing())) {
                begin(self, held, current.landing());
            }
            return;
        }
        combo += latest != null && latest.combo().contains(current) ? 1 : 0;
        finishedAt = System.nanoTime();
        current = null;
    }

    private static boolean touches(Self self, List<Foe> foes, Flourish landing) {
        double reach = landing.beats().getFirst().sweep().reach();
        return foes.stream().anyMatch(foe -> foe.ref().isValid()
            && place(self, foe).distance(self.position()) <= reach);
    }

    private void dash(Self self, Flourish.Leap leap) {
        dashUntil = System.nanoTime() + DASH_NANOS;
        if (leap.breath() > 0) {
            stats(self).subtractStatValue(DefaultEntityStatTypes.getStamina(), leap.breath());
            stats(self).setStatValue(EntityStatType.getAssetMap().getIndex("StaminaRegenDelay"), -2);
        }
        double yaw = self.player().getHeadRotation().yaw();
        double length = Math.hypot(leap.lift(), leap.forward());
        double along = leap.forward() / length;
        Sidestep.push(self, -Math.sin(yaw) * along, leap.lift() / length, -Math.cos(yaw) * along, leap.force(),
            leap.resets() ? ChangeVelocityType.Set : ChangeVelocityType.Add, 3);
    }

    private void sweep(Self self, List<Foe> foes, ItemStack held, Flourish.Beat due) {
        int landed = 0;
        float left = 0;
        for (Foe foe : foes) {
            if (!foe.ref().isValid()) {
                continue;
            }
            Vector3dc place = place(self, foe);
            if (due.sweep().touches(place.distance(self.position()), bearing(self, place), Girth.of(self, foe.ref()))) {
                landed++;
                left = self.commands().getComponent(foe.ref(), EntityStatMap.getComponentType())
                    .get(DefaultEntityStatTypes.getHealth()).get();
                Blow.land(self, foe.ref(), held, due.blow(), combo);
            }
        }
        note(due.blow().replace("_Damage", "") + ":" + landed + (landed == 0 ? "" : "@%.0f".formatted(left)));
    }

    static double bearing(Self self, Vector3dc place) {
        return Rotation3f.lookAt(place.x() - self.position().x(), 0, place.z() - self.position().z()).yaw()
            - self.player().getHeadRotation().yaw();
    }

    static Vector3dc place(Self self, Foe foe) {
        return self.commands().getComponent(foe.ref(), TransformComponent.getComponentType()).getPosition();
    }

    private static EntityStatMap stats(Self self) {
        return self.commands().getComponent(self.ref(), EntityStatMap.getComponentType());
    }
}
