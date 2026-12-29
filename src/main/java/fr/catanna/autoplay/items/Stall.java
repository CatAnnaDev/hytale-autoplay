package fr.catanna.autoplay.items;

import com.google.gson.JsonObject;
import com.hypixel.hytale.builtin.adventure.shop.barter.BarterPage;
import com.hypixel.hytale.builtin.adventure.shop.barter.BarterShopAsset;
import com.hypixel.hytale.builtin.adventure.shop.barter.BarterShopState;
import com.hypixel.hytale.builtin.adventure.shop.barter.BarterTrade;
import com.hypixel.hytale.protocol.packets.interface_.Page;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.pages.PageManager;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import fr.catanna.autoplay.world.Self;
import java.time.Instant;
import java.util.Arrays;

public final class Stall {
    private Stall() {}

    public static int stocked(Self self, String shop, String item) {
        BarterShopAsset asset = BarterShopAsset.getAssetMap().getAsset(shop);
        if (asset == null) {
            return -1;
        }
        Instant now = BarterShopState.getShopGameTime(self.world().getEntityStore().getStore());
        BarterTrade[] trades = BarterShopState.get().getResolvedTrades(asset, now);
        int[] stock = BarterShopState.get().getStockArray(asset, now);
        Satchel bag = new Satchel(self, null);
        for (int index = 0; index < trades.length; index++) {
            BarterTrade trade = trades[index];
            if (trade.getOutput().getItemId().equals(item) && stock[index] > 0 && Arrays.stream(trade.getInput())
                .allMatch(cost -> bag.count(new MaterialQuantity(cost.getItemId(), null, null, 1, null))
                    >= cost.getQuantity())) {
                return index;
            }
        }
        return -1;
    }

    public static void open(Self self, String shop) {
        PlayerRef player = self.commands().getComponent(self.ref(), PlayerRef.getComponentType());
        PageManager pages = pages(self);
        self.commands().run(store -> pages.openCustomPage(self.ref(), store, new BarterPage(player, shop)));
    }

    public static boolean buy(Self self, int trade) {
        if (!(pages(self).getCustomPage() instanceof BarterPage page)) {
            return false;
        }
        JsonObject click = new JsonObject();
        click.addProperty("TradeIndex", Integer.toString(trade));
        click.addProperty("Quantity", "1");
        self.commands().run(store -> page.handleDataEvent(self.ref(), store, click.toString()));
        return true;
    }

    public static void close(Self self) {
        PageManager pages = pages(self);
        self.commands().run(store -> pages.setPage(self.ref(), store, Page.None));
    }

    private static PageManager pages(Self self) {
        return self.commands().getComponent(self.ref(), Player.getComponentType()).getPageManager();
    }
}
