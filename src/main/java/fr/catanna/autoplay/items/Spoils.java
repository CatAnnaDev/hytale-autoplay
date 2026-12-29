package fr.catanna.autoplay.items;

import com.hypixel.hytale.builtin.crafting.component.CraftingManager;
import com.hypixel.hytale.server.core.asset.type.item.config.ItemDrop;
import com.hypixel.hytale.server.core.asset.type.item.config.ItemDropList;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.npc.NPCPlugin;
import com.hypixel.hytale.server.npc.asset.builder.Builder;
import com.hypixel.hytale.server.npc.asset.builder.BuilderInfo;
import com.hypixel.hytale.server.npc.asset.builder.BuilderManager;
import com.hypixel.hytale.server.npc.asset.builder.BuilderSupport;
import com.hypixel.hytale.server.npc.role.Role;
import com.hypixel.hytale.server.npc.role.builders.BuilderRole;
import com.hypixel.hytale.server.npc.role.builders.BuilderRoleVariant;
import com.hypixel.hytale.server.npc.util.expression.ExecutionContext;
import com.hypixel.hytale.server.npc.util.expression.Scope;
import com.hypixel.hytale.server.spawning.ISpawnableWithModel;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntSupplier;

public final class Spoils {
    private static final Set<String> WILDERNESS = Set.of("Creature", "Avian");
    private static final String TAMED = "Tamed_";
    private static final Field PARENT = parentField();

    private final Map<String, Set<String>> rolesByItem = new HashMap<>();
    private final Set<String> wild = new HashSet<>();

    public static Spoils scan() {
        Spoils spoils = new Spoils();
        BuilderManager manager = NPCPlugin.get().getBuilderManager();
        for (BuilderInfo info : manager.getAllBuilders().values()) {
            if (!info.isValid() || !(info.getBuilder() instanceof ISpawnableWithModel creature)
                || !info.getBuilder().isSpawnable()) {
                continue;
            }
            ItemDropList drops = drops(manager, info.getBuilder(), creature);
            if (drops != null && drops.getContainer() != null) {
                spoils.learn(info.getKeyName(), fromWilderness(info.getPath()), drops.getContainer()
                    .getAllDrops(new ArrayList<>()).stream().map(ItemDrop::getItemId).toList());
            }
        }
        return spoils;
    }

    void learn(String role, boolean isWild, List<String> items) {
        if (tamed(role)) {
            return;
        }
        for (String item : items) {
            if (item != null) {
                rolesByItem.computeIfAbsent(item, key -> new HashSet<>()).add(role);
            }
        }
        if (isWild) {
            wild.add(role);
        }
    }

    public Set<String> rolesFor(MaterialQuantity material) {
        if (material.getItemId() != null) {
            return rolesByItem.getOrDefault(material.getItemId(), Set.of());
        }
        Set<String> roles = new HashSet<>();
        rolesByItem.forEach((item, droppers) -> {
            if (CraftingManager.matches(material, new ItemStack(item))) {
                roles.addAll(droppers);
            }
        });
        return roles;
    }

    public boolean wild(String role) {
        return wild.contains(role);
    }

    public static boolean tamed(String role) {
        return role.startsWith(TAMED);
    }

    boolean worthHunting(MaterialQuantity material, IntSupplier blocks) {
        Set<String> roles = rolesFor(material);
        for (String role : roles) {
            if (wild.contains(role)) {
                return true;
            }
        }
        return !roles.isEmpty() && roles.size() > blocks.getAsInt();
    }

    public int size() {
        return rolesByItem.size();
    }

    private static boolean fromWilderness(Path file) {
        for (Path part : file) {
            if (WILDERNESS.contains(part.toString())) {
                return true;
            }
        }
        return false;
    }

    private static ItemDropList drops(BuilderManager manager, Builder<?> builder, ISpawnableWithModel creature) {
        ExecutionContext context = new ExecutionContext();
        context.setScope(creature.createExecutionScope());
        Scope modified = creature.createModifierScope(context);
        if (modified != null) {
            context.setScope(modified);
        }
        Builder<?> root = builder;
        while (root instanceof BuilderRoleVariant variant) {
            root = manager.getCachedBuilder(parentOf(variant), Role.class);
        }
        String list = root instanceof BuilderRole role
            ? role.getDropListId(new BuilderSupport(manager, null, context, root, null)) : null;
        return list == null ? null : ItemDropList.getAssetMap().getAsset(list);
    }

    private static int parentOf(BuilderRoleVariant variant) {
        try {
            return PARENT.getInt(variant);
        } catch (IllegalAccessException denied) {
            throw new IllegalStateException(denied);
        }
    }

    private static Field parentField() {
        try {
            Field field = BuilderRoleVariant.class.getDeclaredField("referenceIndex");
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException missing) {
            throw new ExceptionInInitializerError(missing);
        }
    }
}
