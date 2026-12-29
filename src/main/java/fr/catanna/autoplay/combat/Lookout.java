package fr.catanna.autoplay.combat;

import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatValue;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import fr.catanna.autoplay.motion.Breath;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import org.joml.Vector2d;
import org.joml.Vector3dc;

final class Lookout {
    private static final double CLOSING = 2;
    private static final double CROWD_RANGE = 16;

    private final Reflex reflex = new Reflex();
    private final Weave weave = new Weave();
    private final Flak flak = new Flak();
    private Alarm alarm;
    private Vector2d weaving;

    void watch(float delta, Self self, List<Foe> foes) {
        reflex.watch(delta, self, foes);
        flak.watch(delta, self);
        alarm = null;
        weaving = null;
    }

    float seen(Foe foe) {
        return reflex.seen(foe);
    }

    Bite bite(Foe foe) {
        return reflex.bite(foe);
    }

    Vector3dc assailant() {
        return alarm == null ? null : alarm.place();
    }

    Vector2d weaving() {
        return weaving;
    }

    Alarm raise(Self self, Terrain terrain, List<Foe> foes, double pace, boolean busy) {
        boolean pinned = busy || pressed(foes);
        boolean crowded = foes.stream().filter(foe -> foe.hunting() && foe.distance() < CROWD_RANGE).count() > 1;
        EntityStatMap stats = self.commands().getComponent(self.ref(), EntityStatMap.getComponentType());
        double breath = Breath.left(stats);
        EntityStatValue life = stats.get(DefaultEntityStatTypes.getHealth());
        Alarm dart = null;
        for (Foe foe : foes) {
            Alarm next = reflex.alarm(self, foe);
            if (next == null || !next.worth(life.get(), life.getMax(), breath, crowded)) {
                continue;
            }
            if (pinned || !next.weaves(pace)) {
                alarm = next.graver(alarm) ? next : alarm;
            } else if (next.due() && next.graver(dart)) {
                dart = next;
            }
        }
        weaving = dart == null ? null : weave.heading(terrain, self.position(), dart.place());
        Dart incoming = flak.nearest();
        if (incoming != null) {
            parry(self, terrain, foes, incoming, pace, pinned, breath >= Sidestep.COST && !crowded);
        }
        return alarm;
    }

    private void parry(Self self, Terrain terrain, List<Foe> foes, Dart incoming, double pace, boolean pinned,
                       boolean rested) {
        boolean late = incoming.unavoidable(self.position(), pace);
        weaving = pinned || late ? null : flak.slip(terrain, self.position());
        if (alarm == null && rested && weaving == null) {
            alarm = Alarm.incoming(foes.getFirst(), incoming, self.position());
        }
    }

    String testify(Self self, List<Foe> foes, boolean dodging, boolean busy) {
        StringBuilder story = new StringBuilder(dodging ? "dodging" : busy ? "busy" : "free");
        for (Foe foe : foes) {
            float seen = reflex.seen(foe);
            if (seen > 0 && foe.ref().isValid()) {
                double distance = Performance.place(self, foe).distance(self.position());
                Bite bite = reflex.bite(foe);
                story.append(" %s seen %.2f left %.2f at %.1f reach %.1f".formatted(foe.name(), seen,
                    Reflex.left(seen, bite, distance), distance, bite.reach()));
            }
        }
        return story.append(flak.recall(self.position())).toString();
    }

    static boolean pressed(List<Foe> foes) {
        for (Foe foe : foes) {
            if (foe.hunting() && !foe.bite().ranged() && foe.bite().touches(foe.distance() - CLOSING)) {
                return true;
            }
        }
        return false;
    }
}
