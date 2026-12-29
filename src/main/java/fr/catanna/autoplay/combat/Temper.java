package fr.catanna.autoplay.combat;

import com.hypixel.hytale.server.npc.corecomponents.combat.ActionAttack;
import com.hypixel.hytale.server.npc.role.Role;
import com.hypixel.hytale.server.npc.util.IAnnotatedComponent;
import com.hypixel.hytale.server.npc.util.IAnnotatedComponentCollection;
import it.unimi.dsi.fastutil.ints.Int2BooleanOpenHashMap;
import java.lang.reflect.Field;
import java.util.List;

final class Temper {
    enum Mood { PEACEFUL, WARY, HUNTING }

    private static final List<String> ESCAPES = List.of("Flee", "Panic", "Scared");
    private static final Field ATTACK = attackField();

    private final Int2BooleanOpenHashMap armed = new Int2BooleanOpenHashMap();

    boolean canAttack(Role role) {
        return armed.computeIfAbsent(role.getRoleIndex(), index -> attacks(role));
    }

    static boolean escapes(String state) {
        return !state.contains("Attack") && ESCAPES.stream().anyMatch(state::contains);
    }

    static Mood mood(String state, boolean targeting) {
        return mood(state, targeting, false);
    }

    static Mood mood(String state, boolean targeting, boolean shoots) {
        if (escapes(state)) {
            return targeting && shoots ? Mood.HUNTING : Mood.PEACEFUL;
        }
        boolean waiting = state.startsWith("Idle") || state.startsWith("Alerted") || state.startsWith("Sleep");
        return targeting && !waiting ? Mood.HUNTING : Mood.WARY;
    }

    static boolean attacks(IAnnotatedComponent part) {
        if (part == null) {
            return false;
        }
        if (part instanceof ActionAttack attack) {
            return !"".equals(nameOf(attack));
        }
        if (part.getClass().getSimpleName().startsWith("ActionCombat")) {
            return true;
        }
        if (part instanceof IAnnotatedComponentCollection parts) {
            for (int index = 0; index < parts.componentCount(); index++) {
                if (attacks(parts.getComponent(index))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static Object nameOf(ActionAttack attack) {
        try {
            return ATTACK.get(attack);
        } catch (IllegalAccessException denied) {
            throw new IllegalStateException(denied);
        }
    }

    private static Field attackField() {
        try {
            Field field = ActionAttack.class.getDeclaredField("attack");
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException missing) {
            throw new ExceptionInInitializerError(missing);
        }
    }
}
