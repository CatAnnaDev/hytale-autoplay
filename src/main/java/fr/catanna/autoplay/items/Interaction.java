package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.asset.type.item.config.CraftingRecipe;
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import fr.catanna.autoplay.world.Self;
import org.joml.Vector3i;

public interface Interaction {
    boolean craft(Self self, CraftingRecipe recipe);

    String dress(Self self);

    boolean eat(float delta, Self self);

    default boolean feast(float delta, Self self, int reserve) {
        return false;
    }

    default boolean till(Self self, SectionReader blocks, Vector3i soil) {
        return false;
    }

    default boolean sow(Self self, SectionReader blocks, Vector3i plot) {
        return false;
    }

    default String drink(float delta, Self self, Scene scene) {
        return null;
    }

    void gather(float delta, Self self, Vector3i block);
}
