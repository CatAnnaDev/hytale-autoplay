package fr.catanna.autoplay.combat;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.InteractionManager;
import com.hypixel.hytale.server.core.modules.interaction.InteractionModule;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.corecomponents.combat.ActionAttack;
import com.hypixel.hytale.server.npc.role.Role;
import com.hypixel.hytale.server.npc.util.IAnnotatedComponent;
import com.hypixel.hytale.server.npc.util.IAnnotatedComponentCollection;
import fr.catanna.autoplay.world.Self;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

final class Menace {
    private static final double UNREAD_BITE_PER_HEALTH = 0.1;
    private static final Field ATTACK = field("attack");
    private static final Field PAUSE = field("attackPauseRange");
    private static final Field VARIABLES = field("interactionVars");
    private static final Field TYPE = field("interactionType");

    record Repertoire(Bite worst, Map<String, Bite> moves) {
        Bite facing(String playing) {
            Bite move = playing == null ? null : moves.get(playing);
            return move == null ? worst : move;
        }
    }

    private final Int2ObjectOpenHashMap<Repertoire> known = new Int2ObjectOpenHashMap<>();
    private final Plating plating = new Plating();

    Bite bite(Self self, Ref<EntityStore> ref, Role role, float maxHealth) {
        int index = role.getRoleIndex();
        if (!known.containsKey(index)) {
            known.put(index, read(self, ref, role, maxHealth));
        }
        Repertoire repertoire = known.get(index);
        return plating.soften(self, repertoire.moves().isEmpty() ? repertoire.worst()
            : repertoire.facing(Arsenal.playing(self, ref)));
    }

    private static Repertoire read(Self self, Ref<EntityStore> ref, Role role, float maxHealth) {
        InteractionManager manager = self.commands().getComponent(
            ref, InteractionModule.get().getInteractionManagerComponent());
        List<ActionAttack> attacks = new ArrayList<>();
        gather(role, attacks);
        List<Bite> bites = new ArrayList<>();
        Map<String, Bite> moves = new HashMap<>();
        if (manager != null) {
            for (ActionAttack attack : attacks) {
                InteractionType type = (InteractionType) read(TYPE, attack);
                String root = root(self, ref, manager, type, (String) read(ATTACK, attack));
                Bite bite = measure(self, ref, role, manager, attack);
                if (bite != null) {
                    bites.add(bite);
                    moves.put(root, bite);
                }
            }
            for (Arsenal.Move move : Arsenal.of(self, ref)) {
                moves.put(move.root(), measure(self, ref, manager, InteractionType.Primary, move.root(),
                    move.variables(), move.pause()));
            }
        }
        moves.values().stream().filter(Objects::nonNull).filter(bite -> !bites.contains(bite)).forEach(bites::add);
        Bite worst = worst(bites);
        Bite usual = worst == null ? new Bite(maxHealth * UNREAD_BITE_PER_HEALTH, 1) : worst;
        moves.replaceAll((root, bite) -> bite == null ? usual.idle() : bite.paced(usual.seconds()));
        return new Repertoire(usual, Map.copyOf(moves));
    }

    static Bite worst(List<Bite> bites) {
        Bite melee = null;
        Shot thrown = null;
        for (Bite bite : bites) {
            Shot shot = bite.shot();
            if (shot != null && (thrown == null || shot.blow() / shot.seconds() > thrown.blow() / thrown.seconds())) {
                thrown = shot;
            }
            if ((shot == null || !bite.ranged()) && (melee == null || bite.perSecond() > melee.perSecond())) {
                melee = bite;
            }
        }
        return melee != null ? melee.with(thrown) : thrown == null ? null : Bite.of(thrown);
    }

    @SuppressWarnings("unchecked")
    private static Bite measure(Self self, Ref<EntityStore> ref, Role role, InteractionManager manager,
                                ActionAttack attack) {
        InteractionType type = (InteractionType) read(TYPE, attack);
        Map<String, String> own = (Map<String, String>) read(VARIABLES, attack);
        Map<String, String> variables = own == null ? role.getInteractionVars() : own;
        double[] pause = (double[]) read(PAUSE, attack);
        return measure(self, ref, manager, type, (String) read(ATTACK, attack), ignored -> variables,
            Arsenal.pause(pause));
    }

    private static Bite measure(Self self, Ref<EntityStore> ref, InteractionManager manager, InteractionType type,
                                String attack, Function<InteractionContext, Map<String, String>> variables,
                                double pause) {
        InteractionContext context = InteractionContext.forInteraction(manager, ref, type, self.commands());
        context.setInteractionVarsGetter(variables);
        String root = root(self, ref, manager, type, attack);
        if (root == null || root.isEmpty()) {
            return null;
        }
        Onslaught tally = new Onslaught();
        InteractionManager.walkChain(tally, type, context, RootInteraction.getRootInteractionOrUnknown(root));
        return tally.bite(pause);
    }

    private static String root(Self self, Ref<EntityStore> ref, InteractionManager manager, InteractionType type,
                               String attack) {
        return attack != null ? attack
            : InteractionContext.forInteraction(manager, ref, type, self.commands()).getRootInteractionId(type);
    }

    private static void gather(IAnnotatedComponent part, List<ActionAttack> attacks) {
        if (part instanceof ActionAttack attack) {
            attacks.add(attack);
        } else if (part instanceof IAnnotatedComponentCollection parts) {
            for (int index = 0; index < parts.componentCount(); index++) {
                gather(parts.getComponent(index), attacks);
            }
        }
    }

    private static Object read(Field field, ActionAttack attack) {
        try {
            return field.get(attack);
        } catch (IllegalAccessException denied) {
            throw new IllegalStateException(denied);
        }
    }

    private static Field field(String name) {
        try {
            Field field = ActionAttack.class.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException missing) {
            throw new ExceptionInInitializerError(missing);
        }
    }
}
