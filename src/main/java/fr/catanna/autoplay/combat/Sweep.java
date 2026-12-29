package fr.catanna.autoplay.combat;

import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.none.SelectInteraction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.selector.AOECircleSelector;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.selector.HorizontalSelector;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.selector.StabSelector;
import java.lang.reflect.Field;
import org.joml.Vector3d;

record Sweep(double reach, double halfArc) {
    static final double BODY = 0.45;

    private static final Field SELECTOR = field(SelectInteraction.class, "selector");
    private static final Field ARC_END = field(HorizontalSelector.class, "endDistance");
    private static final Field STAB_END = field(StabSelector.class, "endDistance");

    private static final Field BLAST_RANGE = field(AOECircleSelector.class, "range");
    private static final Field BLAST_OFFSET = field(AOECircleSelector.class, "offset");

    boolean touches(double distance, double bearing, double girth) {
        return distance <= reach + girth
            && Math.abs(Math.IEEEremainder(bearing, 2 * Math.PI)) <= halfArc + Math.atan2(girth, Math.max(distance, girth));
    }

    static double reach(Interaction interaction) {
        if (!(interaction instanceof SelectInteraction)) {
            return 0;
        }
        try {
            Object selector = SELECTOR.get(interaction);
            return selector instanceof HorizontalSelector ? ((Number) ARC_END.get(selector)).doubleValue()
                : selector instanceof StabSelector ? ((Number) STAB_END.get(selector)).doubleValue() : 0;
        } catch (IllegalAccessException denied) {
            throw new IllegalStateException(denied);
        }
    }

    static double burst(Interaction interaction) {
        if (!(interaction instanceof SelectInteraction)) {
            return 0;
        }
        try {
            if (!(SELECTOR.get(interaction) instanceof AOECircleSelector blast)) {
                return 0;
            }
            Vector3d offset = (Vector3d) BLAST_OFFSET.get(blast);
            return BLAST_RANGE.getFloat(blast) + (offset == null ? 0 : Math.hypot(offset.x, offset.z));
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
}
