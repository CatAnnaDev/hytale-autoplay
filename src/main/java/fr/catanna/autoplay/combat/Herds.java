package fr.catanna.autoplay.combat;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.spatial.SpatialResource;
import com.hypixel.hytale.server.core.asset.type.attitude.Attitude;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatValue;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.NPCPlugin;
import com.hypixel.hytale.server.npc.components.NPCComponent;
import com.hypixel.hytale.server.npc.movement.controllers.MotionControllerWalk;
import com.hypixel.hytale.server.npc.role.Role;
import com.hypixel.hytale.server.npc.role.support.WorldSupport;
import fr.catanna.autoplay.items.Spoils;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import org.joml.Vector3d;

public final class Herds implements Fauna {
    private static final double RISK_DISTANCE = 12;
    private static final Comparator<Prey> EASIEST = Comparator.comparingDouble(
        prey -> prey.foe().distance() + (prey.armed() ? RISK_DISTANCE : 0));

    private final Temper temper = new Temper();
    private final Menace menace = new Menace();

    @Override
    public List<Prey> graze(Self self, Spoils spoils, MaterialQuantity wanted, double range) {
        Set<String> roles = spoils.rolesFor(wanted);
        if (roles.isEmpty()) {
            return List.of();
        }
        List<Prey> found = survey(self, spoils, roles::contains, range);
        found.sort(EASIEST);
        return found;
    }

    @Override
    public List<Foe> spot(Self self, Spoils spoils, double range) {
        return survey(self, spoils, role -> true, range).stream().map(Prey::foe).toList();
    }

    private List<Prey> survey(Self self, Spoils spoils, Predicate<String> sought, double range) {
        List<Ref<EntityStore>> nearby = SpatialResource.getThreadLocalReferenceList();
        self.commands().getResource(NPCPlugin.get().getNpcSpatialResource())
            .getSpatialStructure().ordered(self.position(), range, nearby);
        List<Prey> found = new ArrayList<>();
        for (Ref<EntityStore> ref : List.copyOf(nearby)) {
            Prey prey = ref.isValid() ? inspect(self, ref, sought, spoils) : null;
            if (prey != null) {
                found.add(prey);
            }
        }
        return found;
    }

    @Override
    public boolean alive(Self self, Foe foe) {
        if (!foe.ref().isValid()
            || self.commands().getComponent(foe.ref(), DeathComponent.getComponentType()) != null) {
            return false;
        }
        NPCComponent creature = self.commands().getComponent(foe.ref(), NPCComponent.getComponentType());
        EntityStatValue health = health(self, foe.ref());
        return creature != null && foe.name().equals(creature.getRoleName()) && health != null && health.get() > 0;
    }

    private Prey inspect(Self self, Ref<EntityStore> ref, Predicate<String> sought, Spoils spoils) {
        NPCComponent creature = self.commands().getComponent(ref, NPCComponent.getComponentType());
        if (creature == null || creature.getRole() == null || !sought.test(creature.getRoleName())) {
            return null;
        }
        Role role = creature.getRole();
        EntityStatValue health = health(self, ref);
        if (health == null || health.get() <= 0 || role.isInvulnerable()
            || !(role.getActiveMotionController() instanceof MotionControllerWalk) && !temper.canAttack(role)
            || self.commands().getComponent(ref, DeathComponent.getComponentType()) != null
            || !fair(attitude(self, ref), spoils.wild(creature.getRoleName()))) {
            return null;
        }
        Vector3d place = new Vector3d(
            self.commands().getComponent(ref, TransformComponent.getComponentType()).getPosition());
        return new Prey(new Foe(ref, creature.getRoleName(), place, place.distance(self.position()),
            health.get(), health.getMax(),
            menace.bite(self, ref, role, health.getMax()), false), temper.canAttack(role));
    }

    static boolean fair(Attitude attitude, boolean wild) {
        return attitude == Attitude.HOSTILE
            || wild && attitude != Attitude.FRIENDLY && attitude != Attitude.REVERED;
    }

    private static Attitude attitude(Self self, Ref<EntityStore> ref) {
        WorldSupport mood = self.commands().getComponent(ref, WorldSupport.getComponentType());
        if (mood == null) {
            return Attitude.REVERED;
        }
        mood.requireAttitudeCache();
        return mood.getAttitude(ref, self.ref(), self.commands());
    }

    private static EntityStatValue health(Self self, Ref<EntityStore> ref) {
        EntityStatMap stats = self.commands().getComponent(ref, EntityStatMap.getComponentType());
        return stats == null ? null : stats.get(DefaultEntityStatTypes.getHealth());
    }
}
