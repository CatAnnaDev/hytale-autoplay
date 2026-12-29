package fr.catanna.autoplay.combat;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.spatial.SpatialResource;
import com.hypixel.hytale.server.core.asset.type.entityeffect.config.EntityEffect;
import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent;
import com.hypixel.hytale.server.core.modules.entity.component.HeadRotation;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatValue;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.NPCPlugin;
import com.hypixel.hytale.server.npc.components.NPCComponent;
import com.hypixel.hytale.server.npc.role.support.StateSupport;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.joml.Vector3d;
import org.joml.Vector3dc;

public final class Titans {
    private static final double SIGHT = 48;
    private static final float PERIOD_SECONDS = 0.1f;
    private static final String BARREL = "Goblin_Gobliterator_Explosive_Barrel";
    private static final String SWEEPING = "Flamethrower";
    private static final Bite CLUB = new Bite(45, 3, 0.7, 6);

    private Titan seen;
    private float wait;

    public Titan watch(float delta, Self self) {
        wait -= delta;
        if (wait <= 0) {
            wait = PERIOD_SECONDS;
            seen = scan(self);
        }
        return seen;
    }

    private static Titan scan(Self self) {
        List<Ref<EntityStore>> nearby = SpatialResource.getThreadLocalReferenceList();
        self.commands().getResource(NPCPlugin.get().getNpcSpatialResource())
            .getSpatialStructure().ordered(self.position(), SIGHT, nearby);
        List<Vector3dc> barrels = new ArrayList<>();
        Ref<EntityStore> boss = null;
        Phase phase = null;
        for (Ref<EntityStore> ref : nearby) {
            NPCComponent creature = ref.isValid()
                ? self.commands().getComponent(ref, NPCComponent.getComponentType()) : null;
            if (creature == null || creature.getRoleName() == null) {
                continue;
            }
            if (creature.getRoleName().equals(BARREL)) {
                barrels.add(place(self, ref));
            } else if (phase == null) {
                phase = Phase.of(creature.getRoleName());
                boss = phase == null ? null : ref;
            }
        }
        return boss == null ? null : inspect(self, boss, phase, barrels);
    }

    private static Titan inspect(Self self, Ref<EntityStore> ref, Phase phase, List<Vector3dc> barrels) {
        EntityStatMap stats = self.commands().getComponent(ref, EntityStatMap.getComponentType());
        EntityStatValue health = stats == null ? null : stats.get(DefaultEntityStatTypes.getHealth());
        HeadRotation head = self.commands().getComponent(ref, HeadRotation.getComponentType());
        if (health == null || head == null) {
            return null;
        }
        Vector3dc place = place(self, ref);
        Vector3d facing = head.getDirection();
        Foe foe = new Foe(ref, self.commands().getComponent(ref, NPCComponent.getComponentType()).getRoleName(), place,
            place.distance(self.position()), health.get(), health.getMax(), CLUB, true);
        boolean fallen = health.get() <= 0
            || self.commands().getComponent(ref, DeathComponent.getComponentType()) != null;
        return new Titan(foe, phase, omens(self, ref), facing.x, facing.z, fallen, List.copyOf(barrels));
    }

    private static Set<Omen> omens(Self self, Ref<EntityStore> ref) {
        Set<Omen> omens = EnumSet.noneOf(Omen.class);
        EffectControllerComponent effects =
            self.commands().getComponent(ref, EffectControllerComponent.getComponentType());
        if (effects != null) {
            for (int index : effects.getActiveEffects().keySet()) {
                EntityEffect effect = EntityEffect.getAssetMap().getAsset(index);
                Omen omen = effect == null ? null : Omen.of(effect.getId());
                if (omen != null) {
                    omens.add(omen);
                }
            }
        }
        StateSupport state = self.commands().getComponent(ref, StateSupport.getComponentType());
        if (state != null && state.getStateName().contains(SWEEPING)) {
            omens.add(Omen.SWEEP);
        }
        return omens;
    }

    private static Vector3dc place(Self self, Ref<EntityStore> ref) {
        return new Vector3d(
            self.commands().getComponent(ref, TransformComponent.getComponentType()).getPosition());
    }
}
