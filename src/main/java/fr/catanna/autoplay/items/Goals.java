package fr.catanna.autoplay.items;

import java.util.List;
import java.util.stream.Stream;

public final class Goals {
    private static final List<String> METALS = List.of("Crude", "Copper", "Iron", "Thorium", "Cobalt", "Adamantite");
    private static final String PICKAXE = "Tool_Pickaxe_";
    private static final String HATCHET = "Tool_Hatchet_";
    private static final String SWORD = "Weapon_Sword_";
    private static final String DAGGERS = "Weapon_Daggers_";
    private static final List<String> PACKS = List.of(Pack.UPGRADE + 1, Pack.UPGRADE + 2);
    private static final List<Integer> PACK_TIERS = List.of(2, 5);
    private static final List<String> OVENS = List.of("Bench_Furnace", "Bench_Tannery");
    private static final List<String> WORKSHOPS = List.of("Bench_WorkBench", "Bench_Weapon");
    private static final String REPEATER = Launcher.CROSSBOW + "Iron";
    private static final String ARMORY = "Bench_Armour";
    private static final int HIGHEST = 10;
    private static final String OPTIONAL = "_Thorium";
    private static final int LAST = METALS.size() - 1;
    private static final List<String> ARMOR = List.of("_Chest", "_Legs", "_Head", "_Hands");

    public static final List<List<String>> PROGRESSION = progression();
    public static final List<List<String>> MASTERY = Stream.of("Bench_Farming", "Bench_Alchemy")
        .flatMap(bench -> Stream.iterate(2, level -> level <= HIGHEST, level -> level + 1)
            .map(level -> List.of(Ascent.name(bench, level)))).toList();
    public static final List<String> MEALS = List.of("Food_Wildmeat_Cooked", "Food_Fish_Grilled");
    public static final List<String> BLADES =
        Stream.of(SWORD, DAGGERS).flatMap(kind -> atLeast(kind, 0, "").stream()).toList();
    static final List<String> PICKAXES = atLeast(PICKAXE, 0, "");
    public static final String SPARE_TOOL = PICKAXE + METALS.getFirst();
    static final String TROPHY = "Ingredient_Voidheart";
    public static final String MINED = "Ore_";
    public static final String WOOD = "Wood_Trunk";

    private Goals() {}

    static boolean comfort(String goal) {
        Ascent ascent = Ascent.of(goal);
        return ascent != null && OVENS.contains(ascent.bench());
    }

    static boolean optional(String goal) {
        return goal.contains(OPTIONAL) && Ascent.of(goal) == null;
    }

    static int stage(String goal) {
        return goal.startsWith(Quiver.BOW) ? tier(goal) + 1 : tier(goal);
    }

    public static int tier(String item) {
        Ascent ascent = Ascent.of(item);
        if (ascent != null) {
            return OVENS.contains(ascent.bench()) ? LAST - 1 : 2 * ascent.level() - 1;
        }
        int pack = PACKS.indexOf(item);
        if (pack >= 0) {
            return PACK_TIERS.get(pack);
        }
        for (int metal = METALS.size() - 1; metal > 0; metal--) {
            if (item.contains(METALS.get(metal))) {
                return metal;
            }
        }
        return 0;
    }

    private static List<List<String>> progression() {
        Stream<List<String>> start =
            Stream.of(atLeast(HATCHET, 0, ""), atLeast(PICKAXE, 0, ""), atLeast(SWORD, 0, ""));
        return Stream.concat(start, Stream.iterate(1, metal -> metal <= LAST, metal -> metal + 1)
            .flatMap(Goals::outfit)).toList();
    }

    private static Stream<List<String>> outfit(int metal) {
        Stream<List<String>> workshops = WORKSHOPS.stream().flatMap(bench -> ascents(bench, metal));
        Stream<List<String>> armory = ascents(ARMORY, metal);
        Stream<List<String>> arms = Stream.of(
            atLeast(PICKAXE, metal, ""), atLeast(DAGGERS, metal, ""), atLeast(Quiver.BOW, metal - 1, ""));
        Stream<List<String>> repeater = Stream.of(REPEATER).filter(goal -> tier(goal) == metal).map(List::of);
        Stream<List<String>> packs = PACKS.stream().filter(pack -> tier(pack) == metal).map(List::of);
        Stream<List<String>> armor = ARMOR.stream().map(part -> atLeast("Armor_", metal, part));
        Stream<List<String>> hatchet = Stream.of(atLeast(HATCHET, metal, ""));
        Stream<List<String>> ovens = OVENS.stream().flatMap(bench -> ascents(bench, metal));
        return (metal == LAST ? Stream.of(workshops, arms, packs, hatchet, armory, armor)
            : Stream.of(workshops, armory, arms, packs, ovens, armor, repeater, hatchet)).flatMap(goals -> goals);
    }

    private static Stream<List<String>> ascents(String bench, int metal) {
        return Stream.of(2, 3).map(level -> Ascent.name(bench, level))
            .filter(goal -> tier(goal) == metal && !(comfort(goal) && Ascent.of(goal).level() > 2)).map(List::of);
    }

    private static List<String> atLeast(String prefix, int metal, String suffix) {
        return METALS.subList(metal, METALS.size()).stream().map(name -> prefix + name + suffix).toList();
    }
}
