package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Apothecary;
import fr.catanna.autoplay.items.Bill;
import fr.catanna.autoplay.items.Bunk;
import fr.catanna.autoplay.items.Cargo;
import fr.catanna.autoplay.items.Chests;
import fr.catanna.autoplay.items.Contraptions;
import fr.catanna.autoplay.items.Garden;
import fr.catanna.autoplay.items.Goals;
import fr.catanna.autoplay.items.Horizon;
import fr.catanna.autoplay.items.Planner;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.items.Thrift;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import org.joml.Vector3i;

final class Sorting {
    private static final int COMFORTABLE = 12;
    private static final int NEEDED = 5;
    private static final int BATCH = 32;
    private static final int PLENTY = 20;
    private static final List<String> COMFORTS =
        List.of(Goals.SPARE_TOOL, Lantern.TORCH, Bunk.ITEM, Chests.ITEM);

    private Sorting() {}

    static void sort(Kit kit, Self self, Thrift.Depot depot, boolean lodge, boolean desperate,
                     Deque<Thrift.Holding> load, Disposal disposal) {
        Almanac almanac = kit.shared().almanac().join();
        Satchel bag = new Satchel(self, kit.stations());
        List<String> open = new Planner(almanac, bag).open(Goals.PROGRESSION);
        Horizon horizon = Horizon.of(open);
        List<String> near = new ArrayList<>(Apothecary.widen(horizon.near(), bag));
        near.addAll(COMFORTS);
        List<MaterialQuantity> asked = kit.shared().behest().wanted();
        asked.forEach(order -> near.addAll(Collections.nCopies(Math.min(order.getQuantity(), BATCH), order.getItemId())));
        load.clear();
        disposal.clear();
        List<Thrift.Want> wants = Cargo.wants(almanac, near);
        asked.forEach(order -> wants.add(new Thrift.Want(order.getItemId()::equals, order.getQuantity())));
        wants.addAll(Contraptions.wants(self, almanac));
        wants.addAll(Garden.wants());
        wants.addAll(Bill.wants(kit.records().deed()));
        wants.addAll(Cargo.later(almanac, bag, open, horizon.distant()));
        int shortfall = (depot == Thrift.Depot.SACRIFICE ? NEEDED : COMFORTABLE) - Cargo.free(self);
        for (Thrift.Verdict verdict : Thrift.sort(Cargo.holdings(self, almanac.codex()::prized), wants,
            new Thrift.Rule(depot, shortfall, lodge, desperate))) {
            switch (verdict.fate()) {
                case STORE -> {
                    if (glut(kit, self, verdict.holding(), wants)) {
                        disposal.add(verdict.holding());
                    } else {
                        load.add(verdict.holding());
                    }
                }
                case DROP -> disposal.add(verdict.holding());
                case KEEP -> {}
            }
        }
    }

    private static boolean glut(Kit kit, Self self, Thrift.Holding holding, List<Thrift.Want> wants) {
        String item = holding.item();
        if (!common(holding) || wants.stream().anyMatch(want -> want.later() && want.fits().test(item))) {
            return false;
        }
        int stored = 0;
        for (Vector3i chest : kit.records().places(Chests.ITEM)) {
            stored += self.position().distance(chest.x, chest.y, chest.z) <= Chests.PRECIOUS_RANGE
                ? kit.records().hoard().ready(chest, item) : 0;
        }
        return stored >= PLENTY;
    }

    static boolean common(Thrift.Holding holding) {
        return switch (holding.worth()) {
            case GOODS, JUNK -> true;
            case SUPPLY -> holding.item().startsWith("Food_") || holding.item().startsWith("Plant_");
            case GEAR, OUTCLASSED, WORN, TREASURE -> false;
        };
    }
}
