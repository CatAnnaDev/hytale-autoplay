package fr.catanna.autoplay.combat;

import com.hypixel.hytale.protocol.ChangeVelocityType;
import com.hypixel.hytale.protocol.VelocityThresholdStyle;
import com.hypixel.hytale.server.core.asset.type.entityeffect.config.EntityEffect;
import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import com.hypixel.hytale.server.core.modules.entitystats.asset.EntityStatType;
import com.hypixel.hytale.server.core.modules.physics.component.Velocity;
import com.hypixel.hytale.server.core.modules.splitvelocity.VelocityConfig;
import fr.catanna.autoplay.motion.Breath;
import fr.catanna.autoplay.world.Condition;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import fr.catanna.autoplay.world.Terrain.Cell;
import org.joml.Vector3d;
import org.joml.Vector3dc;

final class Sidestep {
    static final float COST = 2;
    static final float SECONDS = 0.25f;
    private static final float FORCE = 13;
    private static final float REST_SECONDS = 0.7f;
    private static final int ROOM = 3;
    private static final int DROP = 3;
    private static final int UNSAFE = -1;
    private static final String SAFE = "Dodge_Invulnerability";
    private static final String REST_DELAY = "StaminaRegenDelay";

    private Sidestep() {}

    static boolean leap(Self self, Terrain terrain, Vector3dc threat) {
        if (!self.states().onGround || Breath.left(stats(self)) < COST || Condition.of(self).rooted()) {
            return false;
        }
        double awayX = threat.x() - self.position().x();
        double awayZ = threat.z() - self.position().z();
        double length = Math.max(Math.hypot(awayX, awayZ), 1e-6);
        double sideX = -awayZ / length;
        double sideZ = awayX / length;
        int left = refuge(terrain, self.position(), -sideX, -sideZ);
        int right = refuge(terrain, self.position(), sideX, sideZ);
        if (Math.max(left, right) < 0) {
            return false;
        }
        double way = right >= left ? 1 : -1;
        effect(self, SAFE);
        effect(self, way > 0 ? "Dodge_Right" : "Dodge_Left");
        push(self, sideX * way, 0, sideZ * way, FORCE, ChangeVelocityType.Set, 5);
        stats(self).subtractStatValue(DefaultEntityStatTypes.getStamina(), COST);
        stats(self).setStatValue(EntityStatType.getAssetMap().getIndex(REST_DELAY), -REST_SECONDS);
        return true;
    }

    static void push(Self self, double x, double y, double z, float force, ChangeVelocityType type, float threshold) {
        VelocityConfig drag = new VelocityConfig();
        drag.setAirResistance(0.97f);
        drag.setAirResistanceMax(0.96f);
        drag.setGroundResistance(0.94f);
        drag.setGroundResistanceMax(0.82f);
        drag.setThreshold(threshold);
        drag.setStyle(VelocityThresholdStyle.Exp);
        self.commands().getComponent(self.ref(), Velocity.getComponentType())
            .addInstruction(new Vector3d(x, y, z).mul(force), drag, type);
    }

    static int refuge(Terrain terrain, Vector3dc from, double dx, double dz) {
        int level = (int) Math.floor(from.y() + 0.2);
        for (int step = 1; step <= ROOM; step++) {
            int x = (int) Math.floor(from.x() + dx * step);
            int z = (int) Math.floor(from.z() + dz * step);
            Cell feet = terrain.at(x, level, z);
            Cell head = terrain.at(x, level + 1, z);
            if (feet == Cell.DANGER || head == Cell.DANGER) {
                return UNSAFE;
            }
            if (!feet.enterable() || !head.enterable()) {
                return step - 1;
            }
            if (!grounded(terrain, x, level, z)) {
                return UNSAFE;
            }
        }
        return ROOM;
    }

    private static boolean grounded(Terrain terrain, int x, int level, int z) {
        for (int below = level - 1; below >= level - 1 - DROP; below--) {
            Cell cell = terrain.at(x, below, z);
            if (cell == Cell.DANGER) {
                return false;
            }
            if (!cell.enterable()) {
                return true;
            }
        }
        return false;
    }

    static int room(Terrain terrain, Vector3dc from, double dx, double dz) {
        int level = (int) Math.floor(from.y() + 0.2);
        int room = 0;
        while (room < ROOM) {
            int x = (int) Math.floor(from.x() + dx * (room + 1));
            int z = (int) Math.floor(from.z() + dz * (room + 1));
            if (!terrain.at(x, level, z).enterable() || !terrain.at(x, level + 1, z).enterable()
                || !terrain.standable(x, level, z) && !terrain.standable(x, level - 1, z)) {
                break;
            }
            room++;
        }
        return room;
    }

    private static void effect(Self self, String id) {
        EntityEffect effect = EntityEffect.getAssetMap().getAsset(id);
        EffectControllerComponent effects =
            self.commands().getComponent(self.ref(), EffectControllerComponent.getComponentType());
        if (effect != null && effects != null) {
            effects.addEffect(self.ref(), effect, self.commands());
        }
    }

    private static EntityStatMap stats(Self self) {
        return self.commands().getComponent(self.ref(), EntityStatMap.getComponentType());
    }
}
