package fr.catanna.autoplay.combat;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatValue;
import com.hypixel.hytale.server.core.modules.entitystats.asset.EntityStatType;
import com.hypixel.hytale.server.core.modules.projectile.config.ProjectileConfig;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import fr.catanna.autoplay.items.Launcher;
import fr.catanna.autoplay.items.Quiver;
import fr.catanna.autoplay.motion.Body;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3dc;

final class Archery {
    static final double NEAREST = 5;
    static final double FARTHEST = 28;

    static final double RUSHED = 9;
    private static final double STRAY_ARROWS = 1.2;
    private static final double LOYAL_BOW = 0.75;
    private static final double SLOWEST_RUSH = 5;
    private static final float COMMITTED = 0.5f;
    private static final float VOLLEY_DRAW = 1.55f;
    private static final float PATIENCE = 0.4f;
    private static final long LAPSE_NANOS = 300_000_000L;
    private static final String ENERGY = "SignatureEnergy";
    private static final String BIG_ARROW = "Projectile_Config_Arrow_Crossbow_Signature";
    private static final List<String> VOLLEY = List.of("Projectile_Config_Volley_Strength_2_Center",
        "Projectile_Config_Volley_Strength_2_Left", "Projectile_Config_Volley_Strength_2_Right");

    private final Body body;
    private final Marksman marksman;
    private final Magazine magazine = new Magazine();
    private final Misfire misfire = new Misfire();
    private final Vector3d heading = new Vector3d();
    private Ref<EntityStore> target;
    private Launcher launcher;
    private float drawn;
    private float recovering;
    private String loosed;
    private long touchedAt = System.nanoTime();

    Archery(Body body) {
        this.body = body;
        marksman = new Marksman(body);
    }

    static boolean suits(double distance, boolean rushing, boolean cornered, double drawn) {
        double nearest = cornered ? NEAREST / 2 : rushing && drawn < COMMITTED ? RUSHED : NEAREST;
        return distance >= nearest && distance <= FARTHEST;
    }

    static double window(double distance, boolean rushing, double closing) {
        return rushing ? Math.max(0, distance - NEAREST) / Math.max(SLOWEST_RUSH, closing) : Double.POSITIVE_INFINITY;
    }

    boolean ready(Self self) {
        return Quiver.ready(self) && !misfire.jammed(System.nanoTime());
    }

    boolean outshoots(Self self, Foe foe, double distance, double damagePerSecond) {
        Launcher best = ready(self)
            ? Quiver.choose(self, foe.health(), Double.POSITIVE_INFINITY) : null;
        return best != null
            && quicker(best.killing(foe.health()), foe.health(), distance, damagePerSecond, drawn() > 0);
    }

    static boolean quicker(double shooting, double health, double distance, double damagePerSecond, boolean drawn) {
        double closing = Math.max(0, distance - Combat.REACH) / Weave.STRIDE + health / Math.max(1, damagePerSecond);
        return shooting * STRAY_ARROWS * (drawn ? LOYAL_BOW : 1) < closing;
    }

    void judge(Self self) {
        marksman.judge(self);
    }

    String loosed() {
        return loosed;
    }

    void lower() {
        drawn = 0;
        magazine.empty();
    }

    float drawn() {
        return System.nanoTime() - touchedAt > LAPSE_NANOS ? 0 : magazine.busy() ? COMMITTED : drawn;
    }

    boolean shoot(float delta, Self self, Terrain terrain, Foe foe, boolean rushing) {
        loosed = null;
        if (!foe.ref().isValid() || !ready(self) || marksman.blocked(foe.ref())) {
            return false;
        }
        Vector3dc place = Performance.place(self, foe);
        follow(delta, foe.ref(), place);
        if (!marksman.open(self, terrain, foe.ref())) {
            return false;
        }
        double window = window(place.distance(self.position()), rushing, marksman.closing(self.position()));
        if (launcher == null || drawn == 0 && !magazine.busy()) {
            launcher = Quiver.choose(self, foe.health(), window);
        }
        ItemStack held = launcher == null ? null : Quiver.draw(self, launcher.item());
        ProjectileConfig arrow = held == null ? null : arrow(held, launcher.repeats());
        if (arrow == null) {
            launcher = null;
            magazine.empty();
            return false;
        }
        boolean aimed = marksman.aim(self, foe.ref(), arrow, heading);
        if (launcher.repeats()) {
            repeat(delta, self, foe, held, arrow, aimed, window);
        } else {
            bend(delta, self, held, arrow, aimed);
        }
        misfire.pass(delta, loosed != null, System.nanoTime());
        return true;
    }

    private void follow(float delta, Ref<EntityStore> ref, Vector3dc place) {
        long now = System.nanoTime();
        boolean lapsed = now - touchedAt > LAPSE_NANOS;
        if (lapsed) {
            magazine.pause();
            drawn = 0;
            recovering = Math.max(0, recovering - (now - touchedAt) * 1e-9f);
        }
        if (lapsed || !ref.equals(target)) {
            target = ref;
            marksman.notice(place);
        } else {
            marksman.follow(delta, place);
        }
        touchedAt = now;
    }

    private void bend(float delta, Self self, ItemStack held, ProjectileConfig arrow, boolean aimed) {
        if (recovering > 0) {
            recovering -= delta;
            return;
        }
        if (drawn == 0) {
            body.act(self, held, "ShootCharging");
        }
        drawn += delta;
        if (drawn < Launcher.DRAW || !aimed || drawn < Launcher.DRAW + PATIENCE && !marksman.steady()) {
            return;
        }
        EntityStatValue energy = charged(self);
        if (energy != null) {
            if (drawn >= VOLLEY_DRAW) {
                spend(self, energy);
                VOLLEY.forEach(id -> release(self, ProjectileConfig.getAssetMap().getAsset(id)));
                settle(self, held, "volley");
            }
        } else if (Quiver.spend(self)) {
            Marksman.loose(self, arrow, heading, 0);
            marksman.fired(self, target, "arrow", drawn - (float) Launcher.DRAW);
            settle(self, held, "arrow");
        }
    }

    private void settle(Self self, ItemStack held, String name) {
        body.act(self, held, "ShootCharged");
        drawn = 0;
        recovering = (float) Launcher.RECOVERY;
        loosed = name;
    }

    private void repeat(float delta, Self self, Foe foe, ItemStack held, ProjectileConfig arrow, boolean aimed,
                        double window) {
        Magazine.Act act = magazine.tick(delta,
            Math.min(Quiver.arrows(self), launcher.shots(foe.health())), window);
        if (act == Magazine.Act.LOAD) {
            body.act(self, held, "Reload");
        }
        if (act != Magazine.Act.FIRE || !aimed) {
            return;
        }
        EntityStatValue energy = charged(self);
        if (energy != null) {
            spend(self, energy);
            release(self, ProjectileConfig.getAssetMap().getAsset(BIG_ARROW));
            body.act(self, held, "ShootCharged");
            loosed = "big bolt";
        } else if (Quiver.spend(self)) {
            Marksman.loose(self, arrow, heading, 0);
            marksman.fired(self, target, "bolt", 0);
            body.act(self, held, "Shoot");
            loosed = "bolt";
        }
        magazine.fired();
    }

    private void release(Self self, ProjectileConfig arrow) {
        if (arrow != null) {
            Marksman.loose(self, arrow, heading, arrow.getSpawnRotationOffset().yaw);
        }
    }

    private static ProjectileConfig arrow(ItemStack held, boolean repeats) {
        return repeats
            ? Marksman.projectile(held, "Standard_Projectile_Launch", "Weapon_Crossbow_Shot_Standard_Projectile")
            : Marksman.projectile(held, "Primary_Shoot_Strength_4", "Weapon_Shortbow_Primary_Shoot_Strength_4");
    }

    private static EntityStatValue charged(Self self) {
        EntityStatValue energy = self.commands().getComponent(self.ref(), EntityStatMap.getComponentType())
            .get(EntityStatType.getAssetMap().getIndex(ENERGY));
        return energy != null && energy.getMax() > 0 && energy.get() >= energy.getMax() ? energy : null;
    }

    private static void spend(Self self, EntityStatValue energy) {
        self.commands().getComponent(self.ref(), EntityStatMap.getComponentType())
            .setStatValue(energy.getIndex(), 0);
    }
}
