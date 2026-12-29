package fr.catanna.autoplay.combat;

import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.asset.type.projectile.config.Projectile;
import com.hypixel.hytale.server.core.entity.ExplosionConfig;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.InteractionManager;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.client.ChainingInteraction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.client.ApplyForceInteraction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.data.Collector;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.data.CollectorTag;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.none.ParallelInteraction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.none.SelectInteraction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.server.DamageEntityInteraction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.server.LaunchProjectileInteraction;
import com.hypixel.hytale.server.core.modules.projectile.config.ProjectileConfig;
import com.hypixel.hytale.server.core.modules.projectile.interaction.ProjectileInteraction;
import fr.catanna.autoplay.items.Tempo;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

final class Onslaught implements Collector {
    private static final double SHORTEST_BLOW = 0.5;
    private static final Swing PENDING = new Swing(-1, Swing.GROUNDED, 0);
    private static final double LEAP_SECONDS = 0.8;
    private static final Field BLAST_DAMAGE = field(ExplosionConfig.class, "entityDamage");
    private static final Field BLAST_RADIUS = field(ExplosionConfig.class, "entityDamageRadius");
    private static final Field LANDS = field(ApplyForceInteraction.class, "waitForGround");

    private final List<Swing> swings = new ArrayList<>();
    private final Tempo tempo = new Tempo();
    private double strongest;
    private double swingStart;
    private int blows;
    private double windup;
    private double first = Swing.GROUNDED;
    private double reach;
    private double burst;
    private double extent;
    private Shot shot;

    void swing() {
        swings.add(PENDING);
        swingStart = tempo.seconds();
        tempo.land();
        extent = 0;
    }

    void add(double strength, double duration) {
        if (strength > 0) {
            if (blows++ == 0) {
                windup = tempo.blow();
                first = leapt();
            }
            if (!swings.isEmpty() && swings.getLast() == PENDING) {
                swings.set(swings.size() - 1, new Swing(tempo.blow() - swingStart, leapt(), span()));
            }
            strongest = Math.max(strongest, strength);
        }
        tempo.pass(duration);
    }

    void launch(double strength, double speed, double blast) {
        if (strength > 0 && speed > 0 && (shot == null || strength > shot.blow())) {
            shot = new Shot(strength, 0, tempo.seconds() - swingStart, speed, blast);
        }
    }

    Bite bite(double pause) {
        double rhythm = Math.max(Math.max(SHORTEST_BLOW, pause), tempo.seconds() / Math.max(1, Math.max(blows, swings.size())));
        Shot thrown = shot == null ? null
            : new Shot(shot.blow(), rhythm, shot.windup(), shot.speed(), shot.blast());
        if (blows == 0) {
            return thrown == null ? null : Bite.of(thrown);
        }
        Swing opening = new Swing(windup, first, span());
        List<Swing> starts = swings.size() < 2 ? List.of()
            : swings.stream().map(swing -> swing == PENDING ? opening : swing).toList();
        Swing lead = starts.isEmpty() ? opening : starts.getFirst();
        return new Bite(strongest, rhythm, lead.windup(),
            usual(), thrown, starts, 1, lead.leap());
    }

    private double leapt() {
        return tempo.leapt() == Swing.GROUNDED ? Swing.GROUNDED : tempo.leapt() - swingStart;
    }

    private double usual() {
        return reach > 0 ? reach : burst > 0 ? burst : Bite.USUAL_REACH;
    }

    private double span() {
        return extent > 0 ? extent : usual();
    }

    @Override
    public boolean collect(CollectorTag tag, InteractionContext context, Interaction interaction) {
        tempo.branch(tag);
        if (tag instanceof ChainingInteraction.ChainingTag) {
            swing();
        }
        if (interaction instanceof LaunchProjectileInteraction bow) {
            launch(Projectile.getAssetMap().getAsset(bow.getProjectileId()));
        } else if (interaction instanceof ProjectileInteraction bow && bow.getConfig() != null) {
            launch(bow.getConfig().getLaunchForce(), impact(bow.getConfig(), context));
        }
        double arc = Sweep.reach(interaction);
        double blast = Sweep.burst(interaction);
        reach = Math.max(reach, arc);
        burst = Math.max(burst, blast);
        extent = Math.max(extent, Math.max(arc, blast));
        boolean leaps = leaps(interaction);
        if (leaps) {
            tempo.leap();
        }
        add(strength(interaction), Math.max(leaps ? LEAP_SECONDS : 0, interaction.getRunTime()));
        return false;
    }

    private void launch(double speed, Onslaught impact) {
        launch(impact.strongest, speed, 0);
    }

    private void launch(Projectile projectile) {
        if (projectile == null) {
            return;
        }
        ExplosionConfig blast = projectile.getExplosionConfig();
        launch(projectile.getDamage() + (blast == null ? 0 : read(BLAST_DAMAGE, blast)),
            projectile.getMuzzleVelocity(), blast == null ? 0 : read(BLAST_RADIUS, blast));
    }

    private static Onslaught impact(ProjectileConfig arrow, InteractionContext context) {
        Onslaught impact = new Onslaught();
        String root = arrow.getInteractions() == null ? null : arrow.getInteractions().get(InteractionType.ProjectileHit);
        if (root != null) {
            InteractionManager.walkInteractions(impact, context, CollectorTag.ROOT,
                RootInteraction.getRootInteractionOrUnknown(root).getInteractionIds());
        }
        return impact;
    }

    private static double strength(Interaction interaction) {
        double strength = 0;
        if (interaction instanceof DamageEntityInteraction blow && blow.getDamageCalculator() != null
            && blow.getDamageCalculator().getBaseDamage() != null) {
            for (float amount : blow.getDamageCalculator().getBaseDamage().values()) {
                strength += amount;
            }
        }
        return strength;
    }

    private static boolean leaps(Interaction interaction) {
        try {
            return interaction instanceof ApplyForceInteraction force && LANDS.getBoolean(force);
        } catch (IllegalAccessException denied) {
            throw new IllegalStateException(denied);
        }
    }

    private static double read(Field field, ExplosionConfig blast) {
        try {
            return field.getFloat(blast);
        } catch (IllegalAccessException denied) {
            throw new IllegalStateException(denied);
        }
    }

    private static Field field(Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException missing) {
            throw new ExceptionInInitializerError(missing);
        }
    }

    @Override
    public void start() {}

    @Override
    public void into(InteractionContext context, Interaction interaction) {
        tempo.enter(interaction instanceof ParallelInteraction,
            interaction instanceof SelectInteraction ? interaction.getRunTime() : 0);
    }

    @Override
    public void outof() {
        tempo.leave();
    }

    @Override
    public void finished() {}
}
