package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import fr.catanna.autoplay.world.Self;
import java.util.List;
import java.util.stream.IntStream;

public final class Readiness {
    private static final int PIECES = 4;
    private static final int HOMELAND = 1;

    private Readiness() {}

    public static int zone(Self self) {
        return zone(worn(self));
    }

    private static List<String> worn(Self self) {
        ItemContainer armor = Satchel.armor(self);
        return IntStream.range(0, armor.getCapacity())
            .mapToObj(slot -> armor.getItemStack((short) slot)).filter(stack -> !ItemStack.isEmpty(stack))
            .map(ItemStack::getItemId).toList();
    }

    static int zone(List<String> worn) {
        return worn.size() < PIECES ? HOMELAND
            : Math.max(HOMELAND, worn.stream().mapToInt(Goals::tier).min().orElse(HOMELAND));
    }
}
