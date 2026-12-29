package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

public final class Tinkering {
    public record Device(String block, String key, List<String> requires, List<String> grants,
                         List<MaterialQuantity> cost) {}

    public record Design(Formula formula, List<String> requires) {}

    public sealed interface Task {
        record Repair(Device device) implements Task {}

        record Make(Formula formula) implements Task {}
    }

    public record Order(List<Task> tasks, Map<String, Integer> materials) {}

    private static final int PLENTY = 1_000_000;

    private final List<Device> devices;
    private final Function<String, Design> designs;
    private final Predicate<Device> repaired;

    public Tinkering(List<Device> devices, Function<String, Design> designs, Predicate<Device> repaired) {
        this.devices = devices;
        this.designs = designs;
        this.repaired = repaired;
    }

    public Order choose(List<String> wishes, ToIntFunction<String> stock) {
        Map<String, Integer> promised = new HashMap<>();
        for (String wish : wishes) {
            Order order = build(wish, item -> Math.max(0, stock.applyAsInt(item) - promised.getOrDefault(item, 0)));
            if (order != null) {
                return order;
            }
            Design design = designs.apply(wish);
            if (design != null) {
                design.formula.inputs().forEach(
                    input -> promised.merge(input.getItemId(), input.getQuantity(), Integer::sum));
            }
        }
        return null;
    }

    Order build(String item, ToIntFunction<String> stock) {
        Draft draft = new Draft(stock);
        return draft.make(item, 1) ? draft.order() : null;
    }

    public Order prepare(String item, ToIntFunction<String> stock) {
        Draft draft = new Draft(stock);
        Design design = designs.apply(item);
        for (String tag : design == null ? List.<String>of() : design.requires) {
            Draft attempt = new Draft(draft);
            if (!attempt.unlock(tag)) {
                break;
            }
            draft = attempt;
        }
        return draft.order();
    }

    public Map<String, Integer> bill(List<String> items) {
        Draft draft = new Draft(item -> designs.apply(item) == null ? PLENTY : 0);
        items.forEach(item -> draft.make(item, 1));
        Map<String, Integer> bill = new LinkedHashMap<>(draft.taken);
        for (Task task : draft.tasks) {
            if (task instanceof Task.Make make && !items.contains(make.formula.output())) {
                bill.merge(make.formula.output(), make.formula.quantity(), Integer::sum);
            }
        }
        return bill;
    }

    private final class Draft {
        private final ToIntFunction<String> stock;
        private final Map<String, Integer> taken;
        private final Map<String, Integer> made;
        private final List<Task> tasks;
        private final Set<String> unlocked;
        private final Set<String> path = new HashSet<>();

        Draft(ToIntFunction<String> stock) {
            this.stock = stock;
            taken = new LinkedHashMap<>();
            made = new HashMap<>();
            tasks = new ArrayList<>();
            unlocked = new HashSet<>();
        }

        Draft(Draft other) {
            stock = other.stock;
            taken = new LinkedHashMap<>(other.taken);
            made = new HashMap<>(other.made);
            tasks = new ArrayList<>(other.tasks);
            unlocked = new HashSet<>(other.unlocked);
        }

        Order order() {
            return new Order(List.copyOf(tasks), taken);
        }

        boolean make(String item, int amount) {
            Design design = designs.apply(item);
            if (design == null || !path.add(item)) {
                return false;
            }
            int times = Math.ceilDiv(amount, design.formula.quantity());
            boolean able = design.requires.stream().allMatch(this::unlock) && secure(design.formula.inputs(), times);
            path.remove(item);
            for (int time = 0; able && time < times; time++) {
                tasks.add(new Task.Make(design.formula));
                made.merge(item, design.formula.quantity(), Integer::sum);
            }
            return able;
        }

        boolean unlock(String tag) {
            if (unlocked.contains(tag)) {
                return true;
            }
            for (Device device : devices) {
                if (!device.grants.contains(tag)) {
                    continue;
                }
                if (!repaired.test(device)) {
                    if (!device.requires.stream().allMatch(this::unlock) || !secure(device.cost, 1)) {
                        return false;
                    }
                    tasks.add(new Task.Repair(device));
                }
                unlocked.addAll(device.grants);
                return true;
            }
            return false;
        }

        private boolean secure(List<MaterialQuantity> inputs, int times) {
            for (MaterialQuantity input : inputs) {
                if (!secure(input.getItemId(), input.getQuantity() * times)) {
                    return false;
                }
            }
            return true;
        }

        private boolean secure(String item, int amount) {
            if (item == null) {
                return false;
            }
            int available = made.getOrDefault(item, 0) + stock.applyAsInt(item) - taken.getOrDefault(item, 0);
            if (available < amount && !make(item, amount - available)) {
                return false;
            }
            int fresh = Math.min(amount, made.getOrDefault(item, 0));
            if (fresh > 0) {
                made.merge(item, -fresh, Integer::sum);
            }
            if (amount > fresh) {
                taken.merge(item, amount - fresh, Integer::sum);
            }
            return true;
        }
    }
}
