package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.items.Step;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

final class Heading {
    record Aside(String goal, String reason) {}

    private static final long GOAL_NANOS = 900_000_000_000L;
    private static final long STEP_NANOS = 120_000_000_000L;
    private static final int KEPT = 3;

    private final Deque<Aside> asides = new ArrayDeque<>();
    private final Deque<String> done = new ArrayDeque<>();
    private String goal;
    private long since;
    private Step step;
    private MaterialQuantity material;
    private int target;
    private String obstacle = "";
    private long steppedAt;

    String favoured(long now) {
        return goal != null && now - since < GOAL_NANOS ? goal : null;
    }

    boolean follow(String next, Supplier<List<String>> pending, long now) {
        if (next.equals(goal)) {
            return false;
        }
        List<String> open = pending.get();
        asides.removeIf(aside -> {
            boolean reached = !open.contains(aside.goal());
            if (reached) {
                finish(aside.goal());
            }
            return reached || aside.goal().equals(next) || aside.goal().equals(goal);
        });
        if (goal != null && open.contains(goal)) {
            push(asides, new Aside(goal, now - since < GOAL_NANOS ? "infaisable pour l'instant" : "trop long"));
        } else if (goal != null) {
            finish(goal);
        }
        goal = next;
        since = now;
        step = null;
        material = null;
        return true;
    }

    void take(Step next, ToIntFunction<MaterialQuantity> owned, long now) {
        MaterialQuantity sought = switch (next) {
            case Step.Gather gather -> gather.material();
            case Step.Hunt hunt -> hunt.material();
            case Step.Seek seek -> seek.material();
            default -> null;
        };
        int missing = switch (next) {
            case Step.Gather gather -> gather.missing();
            case Step.Hunt hunt -> hunt.missing();
            case Step.Seek seek -> seek.missing();
            default -> 0;
        };
        step = next;
        if (sought == null) {
            material = null;
            return;
        }
        int wanted = owned.applyAsInt(sought) + missing;
        if (material == null || !name(material).equals(name(sought)) || wanted > target) {
            steppedAt = now;
        }
        material = sought;
        target = wanted;
    }

    boolean midway(ToIntFunction<MaterialQuantity> owned, long now) {
        return material != null && now - steppedAt < STEP_NANOS && owned.applyAsInt(material) < target;
    }

    void hinder(String cause) {
        obstacle = cause;
    }

    String obstacle() {
        return obstacle;
    }

    String goal() {
        return goal;
    }

    long since() {
        return since;
    }

    Step step() {
        return step;
    }

    MaterialQuantity material() {
        return material;
    }

    int target() {
        return target;
    }

    List<Aside> asides() {
        return List.copyOf(asides);
    }

    List<String> done() {
        return List.copyOf(done);
    }

    private void finish(String reached) {
        done.remove(reached);
        push(done, reached);
    }

    private static <T> void push(Deque<T> kept, T item) {
        kept.addFirst(item);
        if (kept.size() > KEPT) {
            kept.removeLast();
        }
    }

    private static String name(MaterialQuantity material) {
        return material.getItemId() == null ? material.getResourceTypeId() : material.getItemId();
    }
}
