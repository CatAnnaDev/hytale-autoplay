package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.world.Condition;
import fr.catanna.autoplay.world.Self;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

final class Pulse {
    private static final double AHEAD_SECONDS = 10;

    private final Kit kit;
    private Set<String> felt = Set.of();

    Pulse(Kit kit) {
        this.kit = kit;
    }

    String read(Self self) {
        Condition condition = Condition.of(self);
        double tide = kit.threats().foreseen(self, AHEAD_SECONDS) - kit.threats().health(self);
        Set<String> names = condition.spells().stream().map(spell -> spell.trait().name())
            .collect(Collectors.toCollection(TreeSet::new));
        if (!names.equals(felt)) {
            felt = names;
            kit.voice().note("Autoplay feels %s, health %+.1f in %.0f s, pace %.2f, stunned %s".formatted(
                names, tide, AHEAD_SECONDS, condition.pace(), condition.stunned()));
        }
        return condition.spells().isEmpty() ? "EFFETS    AUCUN"
            : "EFFETS    %s   %+.0f PV / 10 S   ALLURE %.0f%%".formatted(condition.spells().stream()
                .map(Pulse::describe).collect(Collectors.joining("  ")), tide, 100 * condition.pace());
    }

    private static String describe(Condition.Spell spell) {
        String name = spell.trait().name().replace('_', ' ').toUpperCase();
        return Double.isInfinite(spell.left()) ? name : "%s %.0fS".formatted(name, spell.left());
    }
}
