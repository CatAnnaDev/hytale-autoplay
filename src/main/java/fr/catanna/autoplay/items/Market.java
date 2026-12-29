package fr.catanna.autoplay.items;

import com.hypixel.hytale.builtin.adventure.shop.barter.BarterItemStack;
import com.hypixel.hytale.builtin.adventure.shop.barter.BarterShopAsset;
import com.hypixel.hytale.builtin.adventure.shop.barter.BarterTrade;
import com.hypixel.hytale.builtin.adventure.shop.barter.FixedTradeSlot;
import com.hypixel.hytale.builtin.adventure.shop.barter.PoolTradeSlot;
import com.hypixel.hytale.builtin.adventure.shop.barter.TradeSlot;
import com.hypixel.hytale.builtin.adventure.shop.barter.WeightedTrade;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Market {
    public record Offer(String shop, String item, int quantity, List<MaterialQuantity> price) {}

    private final Map<String, List<Offer>> offers = new HashMap<>();

    static Market scan() {
        Market market = new Market();
        for (BarterShopAsset shop : BarterShopAsset.getAssetMap().getAssetMap().values()) {
            if (shop.getTrades() != null) {
                Arrays.stream(shop.getTrades()).forEach(trade -> market.learn(shop.getId(), trade));
            }
            if (shop.hasTradeSlots()) {
                for (TradeSlot slot : shop.getTradeSlots()) {
                    market.learn(shop.getId(), slot);
                }
            }
        }
        return market;
    }

    public List<Offer> offers(String item) {
        return offers.getOrDefault(item, List.of());
    }

    private void learn(String shop, TradeSlot slot) {
        if (slot instanceof FixedTradeSlot fixed) {
            learn(shop, fixed.getTrade());
        } else if (slot instanceof PoolTradeSlot pool) {
            for (WeightedTrade trade : pool.getTrades()) {
                learn(shop, trade.getOutput(), trade.getInput());
            }
        }
    }

    private void learn(String shop, BarterTrade trade) {
        learn(shop, trade.getOutput(), trade.getInput());
    }

    private void learn(String shop, BarterItemStack output, BarterItemStack[] input) {
        List<MaterialQuantity> price = Arrays.stream(input)
            .map(cost -> new MaterialQuantity(cost.getItemId(), null, null, cost.getQuantity(), null)).toList();
        if (price.stream().noneMatch(cost -> cost.getItemId().equals(output.getItemId()))) {
            offers.computeIfAbsent(output.getItemId(), key -> new ArrayList<>())
                .add(new Offer(shop, output.getItemId(), output.getQuantity(), price));
        }
    }
}
