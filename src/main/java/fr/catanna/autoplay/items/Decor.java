package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.world.Blueprint;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record Decor(String stone, String planks, String trunk, String roof, String door, String window) {
    private static final String DEFAULT_STONE = "Rock_Stone_Cobble";
    private static final String STONE = "Rock_";
    private static final String COBBLE = "_Cobble";
    private static final String PLANKS = "_Planks";
    private static final String TRUNK = "_Trunk";
    private static final String DOOR = "_Door";
    private static final String WINDOW = "_Window";
    private static final String ROOF = "_Roof";
    private static final String TRIM = "_Decorative";
    private static final String HALF = "_Half";
    private static final String RIDGE = PLANKS + HALF;
    private static final String STAIRS = "_Stairs";
    private static final String BEAM = "_Beam";
    private static final List<String> WOODS = List.of("Wood_Hardwood", "Wood_Redwood");
    private static final int STONE_ROOF = 220;
    private static final int WOODEN_ROOF = 64;

    public static Decor choose(Lore lore, Collection<String> items, ToIntFunction<String> stock,
                               BiPredicate<MaterialQuantity, String> fits) {
        List<String> sorted = items.stream().sorted().toList();
        String stone = DEFAULT_STONE;
        String trunk = null;
        for (String item : sorted) {
            if (item.startsWith(STONE) && item.endsWith(COBBLE) && stock.applyAsInt(item) > stock.applyAsInt(stone)) {
                stone = item;
            }
        }
        String planks = null;
        String door = null;
        String window = null;
        for (String item : sorted) {
            if (!item.startsWith("Wood_") || !item.endsWith(TRUNK) || stock.applyAsInt(item) == 0
                || trunk != null && stock.applyAsInt(item) <= stock.applyAsInt(trunk)) {
                continue;
            }
            String sawn = made(lore, sorted, PLANKS, item, fits);
            String gate = sawn == null ? null : made(lore, sorted, DOOR, sawn, fits);
            if (gate != null) {
                trunk = item;
                planks = sawn;
                door = gate;
                window = made(lore, sorted, WINDOW, sawn, fits);
            }
        }
        return trunk == null ? null
            : new Decor(stone, planks, trunk, stock.applyAsInt(stone) >= STONE_ROOF
                || stock.applyAsInt(trunk) + stock.applyAsInt(planks) < WOODEN_ROOF ? stone : planks, door, window);
    }

    private static String made(Lore lore, List<String> items, String suffix, String from,
                               BiPredicate<MaterialQuantity, String> fits) {
        for (String item : items) {
            Formula formula = item.endsWith(suffix) ? lore.formula(item) : null;
            if (formula != null && formula.inputs().size() == 1 && fits.test(formula.inputs().getFirst(), from)) {
                return item;
            }
        }
        return null;
    }

    public Blueprint cabin() {
        return Cabin.design(new Cabin.Materials(stone, planks, roof, door, window == null ? stone : window, Bunk.ITEM));
    }

    public static Decor of(Blueprint house) {
        String planks = common(house, PLANKS);
        return new Decor(common(house, COBBLE), planks, null, planks, common(house, DOOR), common(house, WINDOW));
    }

    private static String common(Blueprint house, String suffix) {
        return house == null ? null : house.pieces().stream().map(Blueprint.Piece::item).filter(item -> item.endsWith(suffix))
            .collect(Collectors.groupingBy(item -> item, Collectors.counting())).entrySet().stream()
            .max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }

    public Timber timber(Blueprint house, Predicate<String> known) {
        String wood = WOODS.stream().filter(family -> Stream.of(ROOF, TRIM, RIDGE).map(family::concat).allMatch(known))
            .findFirst().orElse("");
        String own = planks.substring(0, planks.length() - PLANKS.length());
        return new Timber(new Cabin.Materials(stone, planks, planks, door, window == null ? stone : window, Bunk.ITEM),
            first(known, planks, common(house, TRIM), wood + TRIM, own + TRIM),
            first(known, planks, common(house, ROOF), wood + ROOF, stone + ROOF),
            first(known, stone, common(house, HALF), wood + RIDGE, stone + HALF),
            first(known, planks, own + STAIRS, wood + STAIRS), first(known, stone, stone + BEAM),
            first(known, planks, own + BEAM));
    }

    private static String first(Predicate<String> known, String otherwise, String... choices) {
        return Stream.of(choices).filter(choice -> choice != null && known.test(choice)).findFirst().orElse(otherwise);
    }

    public String stopgap(String item) {
        String other = item.endsWith(ROOF) ? stone + ROOF : item.endsWith(TRIM) ? planks : item.endsWith(HALF) ? stone + HALF
            : null;
        return item.equals(other) ? null : other;
    }

    public Palette palette(Predicate<String> obtainable) {
        return new Palette(stone, planks, trunk, door, window, obtainable);
    }
}
