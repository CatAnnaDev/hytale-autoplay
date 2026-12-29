package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class Errands {
    record Call(MaterialQuantity material, boolean open) {}

    private final Lore lore;
    private final Forecast forecast;
    private final Prospects prospects;

    Errands(Lore lore, Supplies supplies, Prospects prospects) {
        this.lore = lore;
        this.prospects = prospects;
        forecast = new Forecast(lore, supplies);
    }

    Call before(Step departure, List<String> open, int stage) {
        List<MaterialQuantity> wanted = new ArrayList<>(forecast.raw(open).stream()
            .filter(material -> Homeland.of(material) != Homeland.ANYWHERE).sorted(Homeland.SCARCEST_FIRST).toList());
        if (departure instanceof Step.Return) {
            forecast.raw(open.stream().filter(goal -> Goals.stage(goal) <= stage).toList()).stream()
                .filter(material -> Homeland.of(material) == Homeland.ANYWHERE && precious(material)).forEach(wanted::add);
        }
        Call waiting = null;
        Set<String> seen = new HashSet<>();
        for (MaterialQuantity material : wanted) {
            if (Goals.TROPHY.equals(material.getItemId()) || !seen.add(material.getItemId()) || absent(material) || prospects.hopeless().test(material)) {
                continue;
            }
            if (!prospects.elusive().test(material)) {
                return new Call(material, true);
            }
            waiting = Homeland.of(material) == Homeland.ANYWHERE ? waiting : new Call(material, false);
        }
        return waiting;
    }

    Step whole(Step step, List<String> open) {
        return switch (step) {
            case Step.Gather gather when local(gather.material()) ->
                new Step.Gather(gather.material(), Math.max(gather.missing(), demand(gather.material(), open)));
            case Step.Hunt hunt when local(hunt.material()) ->
                new Step.Hunt(hunt.material(), Math.max(hunt.missing(), demand(hunt.material(), open)));
            default -> step;
        };
    }

    private static boolean local(MaterialQuantity material) {
        return Homeland.of(material) != Homeland.ANYWHERE;
    }

    private int demand(MaterialQuantity material, List<String> open) {
        return forecast.raw(open).stream().filter(need -> need.getItemId().equals(material.getItemId()))
            .mapToInt(MaterialQuantity::getQuantity).sum();
    }

    private boolean absent(MaterialQuantity material) {
        return Homeland.of(material) != Homeland.ANYWHERE && Homeland.of(material) != prospects.zone();
    }

    private boolean precious(MaterialQuantity material) {
        return material.getItemId().startsWith(Goals.MINED) || lore.huntable(material);
    }
}
