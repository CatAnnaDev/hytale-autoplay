package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.builtin.crafting.component.CraftingManager;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.prefab.PrefabStore;
import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Bill;
import fr.catanna.autoplay.items.Prefab;
import fr.catanna.autoplay.items.Reserves;
import fr.catanna.autoplay.items.Decor;
import fr.catanna.autoplay.world.Blueprint;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;

final class Drafts {
    private static final String TRIAL = "debug/build.txt";
    private static final String CABIN = "cabane";

    private final Kit kit;

    Drafts(Kit kit) {
        this.kit = kit;
    }

    String trial() {
        Path file = kit.shared().memory().resolveSibling(TRIAL);
        try {
            return Files.exists(file) ? Files.readString(file).strip() : null;
        } catch (IOException failure) {
            kit.voice().note("Autoplay cannot read " + file + ", " + failure);
            return null;
        }
    }

    Decor decor(Almanac almanac, Reserves reserves) {
        return Decor.choose(almanac, Item.getAssetMap().getAssetMap().keySet(),
            item -> reserves.count(Bill.exactly(item)),
            (material, item) -> CraftingManager.matches(material, new ItemStack(item)));
    }

    Blueprint draw(String name, Almanac almanac, Reserves reserves) {
        Decor decor = decor(almanac, reserves);
        if (decor == null || name == null || name.isEmpty() || name.equals(CABIN)) {
            return decor == null ? null : decor.cabin();
        }
        Path file = PrefabStore.get().findAssetPrefabPath(name);
        if (file == null) {
            kit.voice().note("Autoplay knows no prefab " + name);
            return null;
        }
        try (Reader source = Files.newBufferedReader(file)) {
            return Prefab.read(name, source, decor.palette(item -> almanac.formula(item) != null
                || Item.getAssetMap().getAsset(item) != null && almanac.gatherable(Bill.exactly(item)))::substitute);
        } catch (IOException failure) {
            kit.voice().note("Autoplay cannot read prefab " + name + ", " + failure);
            return null;
        }
    }
}
