package fr.catanna.autoplay.combat;

import com.hypixel.hytale.builtin.npccombatactionevaluator.evaluator.CombatActionEvaluator;
import com.hypixel.hytale.builtin.npccombatactionevaluator.evaluator.CombatActionEvaluatorConfig.BasicAttacks;
import com.hypixel.hytale.builtin.npccombatactionevaluator.evaluator.combatactions.AbilityCombatAction;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.entity.InteractionChain;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.InteractionManager;
import com.hypixel.hytale.server.core.modules.interaction.InteractionModule;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.role.support.CombatSupport;
import fr.catanna.autoplay.world.Self;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

final class Arsenal {
    private static final double ABILITY_PAUSE = 5;
    private static final Field ATTACKS = field(CombatActionEvaluator.class, "basicAttacksBySubState");
    private static final Field VARIABLES = field(AbilityCombatAction.class, "interactionVars");

    record Move(String root, double pause, Function<InteractionContext, Map<String, String>> variables) {}

    private Arsenal() {}

    static List<Move> of(Self self, Ref<EntityStore> ref) {
        CombatActionEvaluator mind = self.commands().getComponent(ref, CombatActionEvaluator.getComponentType());
        List<Move> moves = new ArrayList<>();
        if (mind == null) {
            return moves;
        }
        for (Object set : ((Int2ObjectMap<?>) read(ATTACKS, mind)).values()) {
            if (set instanceof BasicAttacks basics && basics.getAttacks() != null) {
                for (String attack : basics.getAttacks()) {
                    moves.add(new Move(attack, pause(basics.getCooldownRange()), basics::getInteractionVars));
                }
            }
        }
        for (var options : mind.getOptionsBySubState().values()) {
            for (var option : options) {
                if (option.getOption() instanceof AbilityCombatAction ability && ability.getAbility() != null) {
                    moves.add(new Move(ability.getAbility(), ABILITY_PAUSE, variables(ability)));
                }
            }
        }
        return moves;
    }

    static String playing(Self self, Ref<EntityStore> ref) {
        CombatActionEvaluator mind = self.commands().getComponent(ref, CombatActionEvaluator.getComponentType());
        CombatSupport fight = CombatSupport.get(ref, self.commands());
        if (fight == null || !fight.isExecutingAttack()) {
            return null;
        }
        return mind != null && mind.getCurrentAttack() != null ? mind.getCurrentAttack() : chained(self, ref);
    }

    private static String chained(Self self, Ref<EntityStore> ref) {
        InteractionManager manager = self.commands().getComponent(
            ref, InteractionModule.get().getInteractionManagerComponent());
        InteractionChain latest = null;
        if (manager != null) {
            for (InteractionChain chain : manager.getChains().values()) {
                latest = latest == null || chain.getTimestamp() > latest.getTimestamp() ? chain : latest;
            }
        }
        return latest == null ? null : latest.getInitialRootInteraction().getId();
    }

    static double pause(double[] range) {
        return range == null || range.length < 2 ? 0 : (range[0] + range[1]) / 2;
    }

    @SuppressWarnings("unchecked")
    private static Function<InteractionContext, Map<String, String>> variables(AbilityCombatAction ability) {
        Map<String, String> own = (Map<String, String>) read(VARIABLES, ability);
        Map<String, String> known = own == null ? Map.of() : own;
        return ignored -> known;
    }

    private static Object read(Field field, Object owner) {
        try {
            return field.get(owner);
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
