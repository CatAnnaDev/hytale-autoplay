package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

public record Prospects(ToDoubleFunction<MaterialQuantity> scarcity, Predicate<MaterialQuantity> elusive,
                        Predicate<MaterialQuantity> hopeless, int zone) {
    static final Prospects CLEAR = new Prospects(material -> 0, material -> false, material -> false, Homeland.ANYWHERE);
}
