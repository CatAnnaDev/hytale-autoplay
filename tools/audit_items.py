import collections, json, re, sys, zipfile

archive = zipfile.ZipFile(sys.argv[1])
names = [n for n in archive.namelist() if n.startswith('Server/') and n.endswith('.json')]


def load(name):
    try:
        return json.loads(archive.read(name).decode('utf-8-sig'))
    except ValueError:
        return {}


def stem(name):
    return name.rsplit('/', 1)[-1][:-5]


items = {stem(n): load(n) for n in names if n.startswith('Server/Item/Items/')}
drops = {stem(n): load(n) for n in names if n.startswith('Server/Drops/')}
recipes = [load(n) for n in names if n.startswith('Server/Item/Recipes/')]


def merged(name, seen=()):
    own = items.get(name, {})
    parent = own.get('Parent')
    if not parent or parent in seen or parent not in items:
        return own
    base = merged(parent, seen + (name,))
    return join(base, own)


def join(base, own):
    result = dict(base)
    for key, value in own.items():
        result[key] = join(base[key], value) if isinstance(value, dict) and isinstance(base.get(key), dict) else value
    return result


def leaves(node, seen=()):
    found = set()
    if isinstance(node, dict):
        if isinstance(node.get('ItemId'), str):
            found.add(node['ItemId'])
        for key in ('DroplistId', 'DropListId', 'DropList'):
            link = node.get(key)
            if isinstance(link, str) and link in drops and link not in seen:
                found |= leaves(drops[link], seen + (link,))
        for value in node.values():
            found |= leaves(value, seen)
    elif isinstance(node, list):
        for value in node:
            found |= leaves(value, seen)
    return found


full = {name: merged(name) for name in items}
routes = collections.defaultdict(lambda: collections.defaultdict(set))
for name, data in full.items():
    block = data.get('BlockType') or {}
    gathering = block.get('Gathering') or {}
    for item in leaves(gathering):
        if item != name:
            routes[item]['bloc'].add(name)
    for state in ((block.get('State') or {}).get('Definitions') or {}).values():
        if isinstance(state, dict):
            for item in leaves(state.get('Gathering') or {}):
                if item != name:
                    routes[item]['bloc'].add(name)
for name in names:
    if name.startswith('Server/Drops/'):
        kind = name.split('/')[2]
        for item in leaves(load(name)):
            routes[item]['butin:' + kind].add(stem(name))
    if name.startswith('Server/BarterShops/'):
        for slot in re.findall(r'"Output"\s*:\s*\{\s*"ItemId"\s*:\s*"([^"]+)"', archive.read(name).decode('utf-8-sig')):
            routes[slot]['marchand'].add(stem(name))


def learn(recipe, default):
    if not recipe:
        return
    outputs = recipe.get('Output') or []
    primary = (recipe.get('PrimaryOutput') or {}).get('ItemId') or default
    made = {o.get('ItemId') for o in outputs if o.get('ItemId')} | ({primary} if primary else set())
    need = tuple(sorted((i.get('ItemId') or '#' + str(i.get('ResourceTypeId') or i.get('ItemTag')), i.get('Quantity', 1))
                        for i in recipe.get('Input') or []))
    benches = tuple(sorted({(b.get('Id'), b.get('RequiredTierLevel') or 1) for b in recipe.get('BenchRequirement') or []}))
    for item in made:
        routes[item]['recette'].add((need, benches, bool(recipe.get('KnowledgeRequired')),
                                     recipe.get('RequiredMemoriesLevel') or 1, item == primary))


for name, data in items.items():
    learn(data.get('Recipe'), name)
for recipe in recipes:
    learn(recipe, None)

resources = collections.defaultdict(set)
for name, data in full.items():
    for kind in data.get('ResourceTypes') or []:
        resources[kind.get('Id')].add(name)

have = {i for i, r in routes.items() if any(k != 'recette' for k in r)}
stations = {}
for name, data in full.items():
    bench = (data.get('BlockType') or {}).get('Bench') or {}
    if bench.get('Id'):
        stations.setdefault(bench['Id'], set()).add(name)


def met(need):
    return bool(resources[need[1:]] & have) if need.startswith('#') else need in have


grown = True
while grown:
    grown = False
    for item, ways in routes.items():
        if item in have or item not in items:
            continue
        for need, benches, *_ in ways.get('recette', ()):
            if all(met(n) for n, _ in need) and need and any(
                    b == 'Fieldcraft' or stations.get(b, set()) & have for b, _ in benches):
                have.add(item)
                grown = True
                break
report = collections.Counter()
lost = collections.defaultdict(list)
for item in sorted(items):
    ways = routes.get(item, {})
    if item not in have:
        report['sans voie'] += 1
        lost[item.split('_')[0]].append(item)
        continue
    kinds = {k.split(':')[0] for k in ways}
    report['+'.join(sorted(kinds))] += 1
print('objets', len(items))
for key, count in report.most_common():
    print(count, key)
for family, members in sorted(lost.items(), key=lambda e: -len(e[1]))[:45]:
    print(family, len(members), members[:7])
locked = [i for i in have if routes[i].get('recette') and all(w[2] or w[3] > 1 for w in routes[i]['recette']) and set(routes[i]) == {'recette'}]
print('verrouilles', len(locked), sorted(locked)[:40])
print('butin par type', collections.Counter(k for i in items for k in routes.get(i, {})))
only = [i for i in items if i in have and all(k in ('butin:Prefabs', 'butin:Objectives', 'butin:Items', 'marchand', 'butin:Traps') for k in routes[i])]
print('coffre/marchand seulement', len(only), sorted(only)[:60])
