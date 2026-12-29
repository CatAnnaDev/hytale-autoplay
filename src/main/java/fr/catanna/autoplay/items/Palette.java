package fr.catanna.autoplay.items;

import fr.catanna.autoplay.world.Blueprint;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record Palette(String stone, String planks, String trunk, String door, String window,
                      Predicate<String> obtainable) {
    private static final String ROCK = "Rock_";
    private static final String WOOD = "Wood_";
    private static final String FURNITURE = "Furniture_";
    private static final String CRUDE = "Furniture_Crude_";
    private static final String COBBLE = "_Cobble";
    private static final String BRICK = "_Brick";
    private static final String PLANKS = "_Planks";
    private static final Pattern MASONRY = Pattern.compile("_(Cobble|Brick|Half|Roof|Stairs|Wall|Beam|Mossy|Smooth).*");
    private static final Pattern CARPENTRY =
        Pattern.compile("_(Planks|Roof|Stairs|Beam|Fence|Ornate|Decorative|Half).*");
    private static final List<String> SOIL = List.of("Soil_", "Rubble_", "Ore_");
    private static final List<String> GROWN = List.of("_Branch", "_Roots", "_Leaves", "_Sticks");
    private static final List<String> PARTIAL = List.of("_Half", "_Roof", "_Stairs", "_Wall", "_Beam", "_Fence", "_Pillar");

    public String substitute(String block) {
        String name = Blueprint.base(block);
        if (SOIL.stream().anyMatch(name::startsWith)) {
            return Blueprint.ANY;
        }
        if (name.startsWith(ROCK)) {
            return rock(name);
        }
        if (name.startsWith(WOOD)) {
            return wood(name);
        }
        return name.startsWith(FURNITURE) ? furniture(name) : obtainable.test(name) ? name : null;
    }

    private String rock(String name) {
        Matcher shaped = MASONRY.matcher(name);
        if (!shaped.find()) {
            return stone;
        }
        String shape = shaped.group().replace("_Mossy", "");
        String family = stone.replace(COBBLE, "");
        return first(shape, stone, family + shape, family + shape.replace(BRICK, COBBLE));
    }

    private String wood(String name) {
        if (GROWN.stream().anyMatch(name::contains)) {
            return null;
        }
        Matcher shaped = CARPENTRY.matcher(name);
        if (!shaped.find()) {
            return trunk;
        }
        String family = planks.replace(PLANKS, "");
        return first(shaped.group(), planks, family + shaped.group());
    }

    private String furniture(String name) {
        String kind = name.substring(name.lastIndexOf('_') + 1);
        if (kind.equals("Door")) {
            return door;
        }
        if (kind.equals("Window")) {
            return window;
        }
        if (kind.equals("Bed")) {
            return null;
        }
        if (name.contains("_Chest_")) {
            return Chests.ITEM;
        }
        return obtainable.test(name) ? name : obtainable.test(CRUDE + kind) ? CRUDE + kind : null;
    }

    private String first(String shape, String whole, String... wanted) {
        for (String item : wanted) {
            if (item.equals(whole) || obtainable.test(item)) {
                return item;
            }
        }
        return PARTIAL.stream().anyMatch(shape::contains) ? null : whole;
    }
}
