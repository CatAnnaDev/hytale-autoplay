package fr.catanna.autoplay.behavior;

import java.util.regex.Pattern;

final class Names {
    private static final Pattern FAMILY =
        Pattern.compile("^(Tool|Weapon|Ingredient|Armor|Plant|Food|Furniture|Rock|Soil)_(?=.)");
    private static final String BENCH = "Bench_";

    private Names() {}

    static String pretty(String id) {
        String name = id.startsWith(BENCH) ? "Etabli " + id.substring(BENCH.length()) : id;
        return FAMILY.matcher(name).replaceFirst("").replace('_', ' ').trim();
    }
}
