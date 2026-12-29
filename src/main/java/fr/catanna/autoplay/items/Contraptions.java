package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

public final class Contraptions {
    static final String PACK = Pack.UPGRADE + 3;
    static final String KIT = "Tool_Repair_Kit_Goblin";
    private static final int KITS = 2;
    private static final int PORTAL_MEMORIES = 5;
    private static final double DETOUR = 120;

    private Contraptions() {}

    static List<String> wishes(boolean fitting, int kits, double distance) {
        List<String> wishes = new ArrayList<>();
        if (fitting) {
            wishes.add(PACK);
        }
        if (kits < KITS && distance <= DETOUR) {
            wishes.add(KIT);
        }
        return wishes;
    }

    public static Tinkering.Order due(Self self, Almanac almanac, Supplies supplies, double distance) {
        List<String> wishes = wishes(Pack.fits(self, PACK), count(supplies, KIT), distance);
        wishes.addAll(keys(self));
        return wishes.isEmpty() ? null : almanac.laboratory().tinkering().choose(wishes, stock(supplies));
    }

    private static List<String> keys(Self self) {
        Venture deepworks = Venture.DEEPWORKS;
        return Readiness.zone(self) >= deepworks.tier() && Memoirs.level(self) >= PORTAL_MEMORIES
            && Satchel.lacks(self, deepworks.key()) ? List.of(deepworks.key()) : List.of();
    }

    public static Tinkering.Task next(Self self, Almanac almanac, Supplies supplies) {
        Tinkering.Order order = due(self, almanac, supplies, 0);
        if (order == null) {
            order = almanac.laboratory().tinkering().prepare(PACK, stock(supplies));
        }
        return order.tasks().isEmpty() ? null : order.tasks().getFirst();
    }

    public static List<Step.Gather> lacking(Tinkering.Order order, Supplies bag) {
        List<Step.Gather> lacking = new ArrayList<>();
        order.materials().forEach((item, amount) -> {
            int missing = amount - count(bag, item);
            if (missing > 0) {
                lacking.add(new Step.Gather(material(item), missing));
            }
        });
        return lacking;
    }

    public static List<Thrift.Want> wants(Self self, Almanac almanac) {
        List<String> wishes = wishes(!Pack.worn(self, PACK), 0, 0);
        wishes.addAll(keys(self));
        return almanac.laboratory().tinkering().bill(wishes).entrySet().stream()
            .map(need -> new Thrift.Want(need.getKey()::equals, need.getValue())).toList();
    }

    private static ToIntFunction<String> stock(Supplies supplies) {
        return item -> count(supplies, item);
    }

    private static int count(Supplies supplies, String item) {
        return supplies.count(material(item));
    }

    private static MaterialQuantity material(String item) {
        return new MaterialQuantity(item, null, null, 1, null);
    }
}
