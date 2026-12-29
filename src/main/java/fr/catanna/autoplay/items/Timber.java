package fr.catanna.autoplay.items;

public record Timber(Cabin.Materials basics, String trim, String shingle, String ridge, String stairs, String pot,
                     String post) {
    static final String CHEST = Chests.ITEM;
    static final String TORCH = "Furniture_Crude_Torch";
    static final String SOIL = Garden.DIRT;
}
