import collections
import json
import os
import re
import sys
import zipfile

METALS = ["Crude", "Copper", "Iron", "Thorium", "Cobalt", "Adamantite"]
KINDS = ["Tool_Pickaxe_%s", "Tool_Hatchet_%s", "Weapon_Sword_%s", "Weapon_Daggers_%s", "Weapon_Shortbow_%s",
         "Armor_%s_Chest", "Armor_%s_Legs", "Armor_%s_Head", "Armor_%s_Hands"]
PACKS = ["Upgrade_Backpack_1", "Upgrade_Backpack_2"]
SPARES = ["Tool_Repair_Kit_Iron", "Weapon_Arrow_Crude", "Weapon_Crossbow_Iron"]
FOLDERS = ("Server/Item/Items/", "Server/Drops/", "Server/NPC/Roles/", "Server/NPC/Spawn/World/",
           "Server/WorldGen/Biomes/", "Server/WorldGen/CaveTypes/")
WILD = ("Creature", "Avian")


def load(archive):
    trees = {folder: {} for folder in FOLDERS}
    with zipfile.ZipFile(archive) as assets:
        for name in assets.namelist():
            folder = next((known for known in FOLDERS if name.startswith(known)), None)
            if folder and name.endswith(".json"):
                key = name if "WorldGen" in name else os.path.basename(name)[:-5]
                trees[folder][key] = (json.loads(assets.read(name).decode("utf-8-sig")), name)
    return trees


def full(items, name):
    data = items[name][0]
    parent = data.get("Parent")
    return {**full(items, parent), **data} if parent in items and parent != name else data


def loot(drops, node, share=1.0):
    found = collections.defaultdict(float)
    if not isinstance(node, dict):
        return found
    if isinstance(node.get("Item"), dict):
        item = node["Item"]
        low = item.get("QuantityMin", 1)
        if item.get("ItemId"):
            found[item["ItemId"]] += share * (low + item.get("QuantityMax", low)) / 2
        return found
    if "DroplistId" in node:
        return loot(drops, drops.get(node["DroplistId"], ({},))[0].get("Container"), share)
    children = node.get("Containers") or []
    total = sum(child.get("Weight", 100) for child in children) or 1
    rolls = (node.get("RollsMin", 1) + node.get("RollsMax", node.get("RollsMin", 1))) / 2
    for child in children:
        weight = child.get("Weight", 100)
        part = weight / total * rolls if node.get("Type") == "Choice" else weight / 100
        for item, amount in loot(drops, child, share * part).items():
            found[item] += amount
    return found


def drop_list(roles, name):
    data = roles[name][0]
    chosen = data.get("Modify", {}).get("DropList", data.get("DropList"))
    if isinstance(chosen, dict):
        chosen = data.get("Parameters", {}).get(chosen.get("Compute"), {}).get("Value")
    return chosen if chosen is not None or data.get("Reference") not in roles else drop_list(roles, data["Reference"])


def habitats(trees):
    zones = collections.defaultdict(set)
    settled = collections.defaultdict(set)
    for path, (biome, _) in trees["Server/WorldGen/Biomes/"].items():
        zone = path.split("/")[3]
        names = re.findall(r'"Name": "(Env_\w+)"', json.dumps(biome.get("Environment", {})))
        for environment in names:
            zones[environment].add(zone)
            settled[environment + os.path.basename(path)].add(zone)
    homes = collections.defaultdict(set)
    for spawn, _ in trees["Server/NPC/Spawn/World/"].values():
        moons = spawn.get("MoonPhaseWeightModifiers")
        if moons and not any(moons):
            continue
        for creature in spawn.get("NPCs", []):
            for environment in spawn.get("Environments", []):
                homes[creature["Id"]] |= zones[environment]
    return homes, settled


def ranks(zones):
    return ",".join(sorted({zone[4] for zone in zones if zone.startswith("Zone") and "Ocean" not in zone}))


def main(archive, target):
    trees = load(archive)
    items, drops, roles = (trees[folder] for folder in FOLDERS[:3])
    homes, settled = habitats(trees)
    lines, raw, stations, seen = [], set(), {}, set()
    for name in items:
        bench = (full(items, name).get("BlockType") or {}).get("Bench")
        if bench and full(items, name).get("Recipe"):
            stations.setdefault(bench["Id"], (name, bench))

    def words(inputs):
        return " ".join("%s:%d" % (part.get("ItemId") or "#" + part["ResourceTypeId"], part.get("Quantity", 1))
                        for part in inputs)

    def visit(name):
        if name in seen:
            return
        seen.add(name)
        recipe = full(items, name).get("Recipe") if name in items else None
        benches = [bench for bench in (recipe or {}).get("BenchRequirement", [])
                   if "Salvage" not in bench["Id"] and bench.get("Type") in ("Crafting", "Processing")]
        if not benches or recipe.get("KnowledgeRequired") or (recipe.get("RequiredMemoriesLevel") or 1) > 1:
            raw.add(name)
            return
        hand = next((bench for bench in benches if bench["Id"] == "Fieldcraft"), None)
        bench = hand or min(benches, key=lambda option: option.get("RequiredTierLevel") or 1)
        lines.append("recipe\t%s\t%d\t%s\t%s\t%d\t%s\t%s" % (
            name, recipe.get("OutputQuantity") or 1, "-" if hand else bench["Id"], bench["Type"],
            bench.get("RequiredTierLevel") or 1, recipe.get("TimeSeconds") or 0, words(recipe["Input"])))
        for part in recipe["Input"]:
            visit(part.get("ItemId") or "#" + part["ResourceTypeId"])
        if not hand and bench["Id"] in stations:
            item, block = stations[bench["Id"]]
            if item not in seen:
                visit(item)
                levels = [words(level["UpgradeRequirement"]["Material"]) for level in block.get("TierLevels", [])
                          if level.get("UpgradeRequirement")]
                lines.append("bench\t%s\t%s\t%s\t%s" % (
                    item, bench["Id"], "fuel" if block.get("Fuel") else "-", "|".join(levels)))
                for level in block.get("TierLevels", []):
                    for part in (level.get("UpgradeRequirement") or {}).get("Material", []):
                        visit(part.get("ItemId") or "#" + part["ResourceTypeId"])

    for kind in KINDS:
        for metal in METALS:
            if kind % metal in items:
                visit(kind % metal)
    for extra in PACKS + SPARES:
        visit(extra)

    veins = collections.defaultdict(set)
    for cave, name in trees["Server/WorldGen/CaveTypes/"].values():
        veins[cave.get("Name")] |= {config["CaveConfig"] for config in cave.get("CaveConfigs", [])}
    forests = collections.defaultdict(set)
    for path in trees["Server/WorldGen/Biomes/"]:
        forests[os.path.basename(path)[:-5]].add(path.split("/")[3])
    for item in sorted(raw):
        blocks = 0
        quality = 0
        for name in items:
            gathering = (full(items, name).get("BlockType") or {}).get("Gathering") or {}
            for way in ("Breaking", "Soft", "Harvest"):
                rule = gathering.get(way) or {}
                source = rule.get("DropList")
                node = source.get("Container") if isinstance(source, dict) \
                    else drops.get(source, ({},))[0].get("Container") if source else None
                given = loot(drops, node) if source else {rule.get("ItemId") or name: 1} if rule else {}
                if given.get(item, 0) > 0:
                    blocks += 1
                    quality = max(quality, rule.get("Quality") or 0)
                    break
        if item.startswith("Ore_"):
            zones = ranks(veins[item[4:]])
        elif item.startswith("Wood_") and item.endswith("_Trunk"):
            kind = item[5:-6]
            zones = ranks({zone for biome, places in forests.items() if kind in biome for zone in places})
        else:
            zones = "1,2,3,4"
        if blocks or item.startswith("#"):
            lines.append("block\t%s\t%d\t%d\t%s" % (item, blocks, quality, zones))
    biomes = trees["Server/WorldGen/Biomes/"]
    for role, (data, path) in sorted(roles.items()):
        if data.get("Type") not in ("Variant", "Generic") or "/_Core/" in path or role.startswith("Tamed_"):
            continue
        given = loot(drops, drops.get(drop_list(roles, role), ({},))[0].get("Container"))
        carried = {item: amount for item, amount in given.items() if item in raw}
        if not carried:
            continue
        clan = role.split("_")[0]
        villages = {place.split("/")[3] for place, (biome, _) in biomes.items()
                    if "Village_" + clan in place or re.search(r"Env_\w*_%s\w*_?Village" % clan,
                                                               json.dumps(biome.get("Environment", {})))}
        lines.append("game\t%s\t%s\t%s\t%s" % (
            role, "wild" if any(part in WILD for part in path.split("/")) else "foe",
            ranks(homes[role] | villages) or "-",
            " ".join("%s:%.2f" % pair for pair in sorted(carried.items()))))
    for metal in METALS:
        specs = full(items, "Tool_Pickaxe_" + metal)["Tool"]["Specs"]
        lines.append("pick\tTool_Pickaxe_%s\t%d" % (
            metal, next(spec.get("Quality") or 0 for spec in specs if spec["GatherType"] == "OreAdamantite")))
    carried = {line.split("\t")[1] for line in lines if line.startswith("recipe")} | raw
    for item in sorted(carried & items.keys()):
        if full(items, item).get("MaxStack"):
            lines.append("stack\t%s\t%d" % (item, full(items, item)["MaxStack"]))
    with open(target, "w", encoding="utf-8") as output:
        output.write("\n".join(sorted(lines)) + "\n")


main(sys.argv[1], sys.argv[2])
