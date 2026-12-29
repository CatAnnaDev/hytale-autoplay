package fr.catanna.autoplay.combat;

import com.hypixel.hytale.server.npc.movement.controllers.MotionController;
import com.hypixel.hytale.server.npc.role.Role;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.spatial.SpatialResource;
import com.hypixel.hytale.server.core.asset.type.attitude.Attitude;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatValue;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.NPCPlugin;
import com.hypixel.hytale.server.npc.components.NPCComponent;
import com.hypixel.hytale.server.npc.role.support.CombatSupport;
import com.hypixel.hytale.server.npc.role.support.MarkedEntitySupport;
import com.hypixel.hytale.server.npc.role.support.StateSupport;
import com.hypixel.hytale.server.npc.role.support.WorldSupport;
import fr.catanna.autoplay.world.Condition;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3d;
import org.joml.Vector3dc;

public final class Threats implements Awareness {
    private static final double SIGHT = 28;
    private static final float PERIOD_SECONDS = 0.2f;
    private static final double GRAVE_RANGE = 12;
    private static final long GRAVE_NANOS = 120_000_000_000L;
    private static final long GRUDGE_NANOS = 3_000_000_000L;
    private static final long BLOW_NANOS = 5_000_000_000L;
    private static final long SHUN_NANOS = 20_000_000_000L;
    private static final double SHUN_RANGE = 4;

    private record Grave(Vector3dc place, long dugAt) {}

    record Shun(long since, int times) {
        static Shun again(Shun last, long now) {
            return new Shun(now, last == null ? 1 : last.times + 1);
        }

        boolean holds(double distance, long now) {
            return distance > SHUN_RANGE / times && now - since < SHUN_NANOS;
        }
    }

    private final Temper temper = new Temper();
    private final Menace menace = new Menace();
    private List<Foe> foes = List.of();
    private final List<Grave> graves = new ArrayList<>();
    private final Map<Ref<EntityStore>, Long> grudges = new HashMap<>();
    private final Map<Ref<EntityStore>, Long> blows = new HashMap<>();
    private final Map<Ref<EntityStore>, Shun> shunned = new HashMap<>();
    private float wait;

    @Override
    public List<Foe> watch(float delta, Self self) {
        wait -= delta;
        if (wait <= 0) {
            wait = PERIOD_SECONDS;
            foes = scan(self);
        }
        return foes;
    }

    @Override
    public void forget() {
        foes = List.of();
        wait = 0;
    }

    @Override
    public void mourn(Vector3dc place) {
        graves.add(new Grave(new Vector3d(place), System.nanoTime()));
    }

    @Override
    public void shun(Foe foe) {
        shunned.put(foe.ref(), Shun.again(shunned.get(foe.ref()), System.nanoTime()));
        forget();
    }

    private boolean shunned(Ref<EntityStore> ref, double distance) {
        Shun shun = shunned.get(ref);
        return shun != null && shun.holds(distance, System.nanoTime());
    }

    @Override
    public void forgive(Vector3dc place) {
        graves.removeIf(grave -> grave.place.distance(place) < GRAVE_RANGE);
    }

    @Override
    public boolean near(Vector3dc place, double range) {
        for (Foe foe : foes) {
            if (foe.position().distanceSquared(place) < range * range) {
                return true;
            }
        }
        graves.removeIf(grave -> System.nanoTime() - grave.dugAt > GRAVE_NANOS);
        for (Grave grave : graves) {
            if (grave.place.distanceSquared(place) < GRAVE_RANGE * GRAVE_RANGE) {
                return true;
            }
        }
        return false;
    }

    @Override
    public List<Vector3dc> perils() {
        return foes.stream().map(Foe::position).toList();
    }

    @Override
    public Vector3dc locate(Self self, Foe foe) {
        return foe.ref().isValid()
            ? self.commands().getComponent(foe.ref(), TransformComponent.getComponentType()).getPosition()
            : foe.position();
    }

    @Override
    public float health(Self self) {
        EntityStatValue health = healthOf(self, self.ref());
        return health == null ? 0 : health.get();
    }

    @Override
    public float foreseen(Self self, double seconds) {
        EntityStatValue health = healthOf(self, self.ref());
        return health == null ? 0
            : (float) Math.min(health.getMax(), health.get() + Prognosis.tide(self, seconds, health.getMax()));
    }

    @Override
    public double pace(Self self) {
        return Condition.of(self).pace();
    }

    @Override
    public float vigor(Self self) {
        EntityStatValue health = healthOf(self, self.ref());
        return health == null ? 0 : health.get() / Math.max(1, health.getMax());
    }

    private List<Foe> scan(Self self) {
        List<Ref<EntityStore>> nearby = SpatialResource.getThreadLocalReferenceList();
        self.commands().getResource(NPCPlugin.get().getNpcSpatialResource())
            .getSpatialStructure().ordered(self.position(), SIGHT, nearby);
        grudges.keySet().removeIf(ref -> !ref.isValid());
        blows.keySet().removeIf(ref -> !ref.isValid());
        shunned.keySet().removeIf(ref -> !ref.isValid());
        List<Foe> found = new ArrayList<>();
        for (Ref<EntityStore> ref : List.copyOf(nearby)) {
            Foe foe = ref.isValid() ? inspect(self, ref) : null;
            if (foe != null && (foe.striking() || !shunned(ref, foe.distance()))) {
                found.add(foe);
            }
        }
        return found;
    }

    private Foe inspect(Self self, Ref<EntityStore> ref) {
        NPCComponent creature = self.commands().getComponent(ref, NPCComponent.getComponentType());
        EntityStatValue health = healthOf(self, ref);
        if (creature == null || creature.getRole() == null || health == null || health.get() <= 0
            || self.commands().getComponent(ref, DeathComponent.getComponentType()) != null) {
            return null;
        }
        if (!temper.canAttack(creature.getRole())) {
            return null;
        }
        StateSupport state = self.commands().getComponent(ref, StateSupport.getComponentType());
        String doing = state == null ? "" : state.getStateName();
        Bite bite = menace.bite(self, ref, creature.getRole(), health.getMax());
        if (bite.harmless()) {
            return null;
        }
        Temper.Mood mood = Temper.mood(doing, hunts(self, ref), bite.shot() != null);
        long now = System.nanoTime();
        if (mood == Temper.Mood.HUNTING) {
            grudges.put(ref, now);
            CombatSupport attack = CombatSupport.get(ref, self.commands());
            if (attack != null && attack.isExecutingAttack()) {
                blows.put(ref, now);
            }
        } else if (Temper.escapes(doing)) {
            grudges.remove(ref);
            blows.remove(ref);
        }
        boolean hunting = now - grudges.getOrDefault(ref, now - GRUDGE_NANOS) < GRUDGE_NANOS;
        if (mood == Temper.Mood.PEACEFUL && !hunting || !hunting && !hostile(self, ref)) {
            return null;
        }
        Vector3dc place = new Vector3d(
            self.commands().getComponent(ref, TransformComponent.getComponentType()).getPosition());
        return new Foe(ref, creature.getRoleName(), place, place.distance(self.position()),
            health.get(), health.getMax(),
            bite, hunting, speed(creature.getRole()), hunting && now - blows.getOrDefault(ref, now - BLOW_NANOS) < BLOW_NANOS);
    }

    private static double speed(Role role) {
        MotionController motion = role.getActiveMotionController();
        return motion == null ? 0 : motion.getMaximumSpeed();
    }

    private static boolean hunts(Self self, Ref<EntityStore> ref) {
        MarkedEntitySupport marks = self.commands().getComponent(ref, MarkedEntitySupport.getComponentType());
        return marks != null && self.ref().equals(marks.getMarkedEntityRef(MarkedEntitySupport.DEFAULT_TARGET_SLOT));
    }

    private static boolean hostile(Self self, Ref<EntityStore> ref) {
        WorldSupport mood = self.commands().getComponent(ref, WorldSupport.getComponentType());
        if (mood == null) {
            return false;
        }
        mood.requireAttitudeCache();
        return mood.getAttitude(ref, self.ref(), self.commands()) == Attitude.HOSTILE;
    }

    private static EntityStatValue healthOf(Self self, Ref<EntityStore> ref) {
        EntityStatMap stats = self.commands().getComponent(ref, EntityStatMap.getComponentType());
        return stats == null ? null : stats.get(DefaultEntityStatTypes.getHealth());
    }
}
