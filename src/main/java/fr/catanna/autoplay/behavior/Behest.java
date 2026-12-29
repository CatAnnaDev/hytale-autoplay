package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.items.Codex;
import fr.catanna.autoplay.items.Goals;
import fr.catanna.autoplay.items.Plan;
import fr.catanna.autoplay.items.Planner;
import fr.catanna.autoplay.items.Quiver;
import fr.catanna.autoplay.items.Step;
import fr.catanna.autoplay.items.Supplies;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Survey;
import org.joml.Vector3dc;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;

public final class Behest {
    private record Order(MaterialQuantity material) {}

    private static final String RAID = "raid";
    private static final int NONE = 0;
    private static final int ARROWS = 40;
    private static final String SWEPT = "swept";
    private static final int FEWEST = 16;
    private static final int BATCH = 4;
    private static final long ARMING_NANOS = 180_000_000_000L;
    private static final long TENACITY_NANOS = 120_000_000_000L;

    private final List<Order> orders = new CopyOnWriteArrayList<>();
    private final List<Swept.Camp> swept = new CopyOnWriteArrayList<>();
    private volatile String raid;
    private volatile boolean arming;
    private volatile boolean idle;
    private volatile long idleAt;
    private volatile long placedAt = System.nanoTime();
    private String awaited = "";
    private final Path file;

    public Behest(Path file) {
        this.file = file;
        for (String line : read(file)) {
            String[] words = line.split("\t");
            if (words[0].equals(RAID)) {
                raid = words[1];
            } else if (words[0].equals(SWEPT)) {
                swept.add(new Swept.Camp(Integer.parseInt(words[1]), Integer.parseInt(words[2]), Long.parseLong(words[3])));
            } else {
                orders.add(order(words[0], Integer.parseInt(words[1])));
            }
        }
    }

    private static List<String> read(Path file) {
        try {
            return Files.exists(file) ? Files.readAllLines(file) : List.of();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private synchronized void save() {
        List<String> lines = new ArrayList<>();
        if (raid != null) {
            lines.add(RAID + "\t" + raid);
        }
        swept.forEach(camp -> lines.add(SWEPT + "\t" + camp.x() + "\t" + camp.z() + "\t" + camp.at()));
        orders.forEach(order -> lines.add(order.material.getItemId() + "\t" + order.material.getQuantity()));
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, lines);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    List<MaterialQuantity> wanted() {
        return orders.stream().map(Order::material).toList();
    }

    private static Order order(String item, int amount) {
        return new Order(new MaterialQuantity(item, null, null, amount, null));
    }

    String title() {
        if (raid != null) {
            return "ASSAUT DU CAMP " + raid.toUpperCase(Locale.ROOT);
        }
        MaterialQuantity first = orders.getFirst().material;
        return "COMMANDE " + first.getQuantity() + " " + Names.pretty(first.getItemId());
    }

    public void place(String item, int amount) {
        placedAt = System.nanoTime();
        idle = false;
        orders.removeIf(order -> order.material.getItemId().equals(item));
        orders.add(order(item, amount));
        save();
    }

    public void assault(String clan) {
        placedAt = System.nanoTime();
        raid = clan;
        save();
    }

    String raid() {
        return raid;
    }

    boolean armed(int arrows) {
        long now = System.nanoTime();
        arming = now - placedAt <= ARMING_NANOS && arrows < (arming ? ARROWS : FEWEST);
        return !arming;
    }

    Survey inhabited(Survey survey) {
        long now = System.currentTimeMillis();
        swept.removeIf(camp -> !camp.empty(now));
        return swept.isEmpty() ? survey : new Swept(survey, swept);
    }

    void raided(Vector3dc cleared) {
        raid = null;
        if (cleared != null) {
            swept.add(new Swept.Camp((int) Math.floor(cleared.x()), (int) Math.floor(cleared.z()), System.currentTimeMillis()));
        }
        save();
    }

    public void cancel() {
        raid = null;
        orders.clear();
        save();
    }

    long placedAt() {
        return placedAt;
    }

    boolean pending() {
        return raid != null || !orders.isEmpty() && !(idle && System.nanoTime() - idleAt >= TENACITY_NANOS);
    }

    Plan plan(Self self, Voice voice, Planner planner, Supplies supplies, Codex codex) {
        for (Order order : orders) {
            MaterialQuantity material = order.material;
            if (supplies.count(material) >= material.getQuantity()) {
                orders.remove(order);
                save();
                voice.say(self, "Commande remplie : " + material.getQuantity() + " " + Names.pretty(material.getItemId()));
            }
        }
        int arrows = Quiver.arrows(self);
        if (raid != null && !armed(arrows)) {
            Plan arming = planner.acquire(Quiver.ARROW, Math.min(BATCH, ARROWS - arrows));
            if (arming != null && !(arming.step() instanceof Step.Hunt)) {
                return arming;
            }
        }
        if (orders.isEmpty() || !equipped(planner)) {
            return null;
        }
        for (Order order : orders) {
            MaterialQuantity material = order.material;
            Plan plan = planner.acquire(material.getItemId(), material.getQuantity() - supplies.count(material));
            if (plan != null) {
                idle = false;
                return plan;
            }
        }
        idleAt = idle ? idleAt : System.nanoTime();
        idle = true;
        MaterialQuantity first = orders.getFirst().material;
        if (!first.getItemId().equals(awaited)) {
            awaited = first.getItemId();
            voice.note("Autoplay: Rien de faisable pour l'instant, garde la commande " + Names.pretty(awaited) + reason(codex, first));
        }
        return null;
    }

    private static boolean equipped(Planner planner) {
        List<String> open = planner.open(Goals.PROGRESSION);
        return open.isEmpty() || Goals.tier(open.getFirst()) > NONE;
    }

    private static String reason(Codex codex, MaterialQuantity material) {
        String lock = codex.lock(material.getItemId());
        return lock.isEmpty() ? "" : ", il faut " + lock;
    }
}
