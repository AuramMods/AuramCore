package art.arcane.auram.client.controls;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.ModList;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class ControlCatalog {
    private static final Set<String> VANILLA_CATEGORIES = Set.of("movement", "gameplay", "inventory", "multiplayer", "ui", "misc", "creative");
    private final ClientControls controls;
    private long revision = -1;
    private List<Action> actions = List.of();
    private final Map<String, List<Action>> byKey = new HashMap<>();

    record Action(String id, Component label, String mod, ControlLayers.Resolved effective,
                  ControlLayers.Resolved fallback, List<Component> conflicts) {
        BindingValue binding() { return effective.value(); }
        boolean matches(String query) {
            String text = label.getString() + " " + id + " " + mod + " " + keyText(binding()).getString() + " " + binding().encode();
            return text.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT).trim());
        }
    }

    ControlCatalog(ClientControls controls) { this.controls = controls; }

    List<Action> actions() {
        refresh();
        return actions;
    }

    List<Action> forKey(String key) {
        refresh();
        return byKey.getOrDefault(key, List.of());
    }

    private void refresh() {
        if (revision == controls.revision()) return;
        revision = controls.revision();
        var values = new ArrayList<>(controls.mappings().values());
        Map<String, List<Component>> collisions = new HashMap<>();
        for (int i = 0; i < values.size(); i++) {
            var first = values.get(i);
            if (first.isUnbound()) continue;
            for (int j = i + 1; j < values.size(); j++) {
                var second = values.get(j);
                if (second.isUnbound() || !overlaps(first, second)) continue;
                collisions.computeIfAbsent(first.getName(), ignored -> new ArrayList<>()).add(Component.translatable(second.getName()));
                collisions.computeIfAbsent(second.getName(), ignored -> new ArrayList<>()).add(Component.translatable(first.getName()));
            }
        }
        var modNames = new HashMap<String, String>();
        ModList.get().getMods().forEach(info -> modNames.put(info.getModId(), info.getDisplayName()));
        var ids = modNames.keySet().stream().sorted(Comparator.comparingInt(String::length).reversed()).toList();
        actions = values.stream().map(mapping -> {
            String id = mapping.getName();
            return new Action(id, Component.translatable(id), owner(mapping, ids, modNames), controls.layers().resolve(id),
                    controls.layers().inherit(id), List.copyOf(collisions.getOrDefault(id, List.of())));
        }).sorted(Comparator.comparing((Action item) -> item.label().getString(), String.CASE_INSENSITIVE_ORDER)).toList();
        byKey.clear();
        for (var action : actions) {
            if (action.binding().bound()) byKey.computeIfAbsent(action.binding().key(), ignored -> new ArrayList<>()).add(action);
        }
    }

    private static boolean overlaps(KeyMapping first, KeyMapping second) {
        var a = first.getKeyConflictContext();
        var b = second.getKeyConflictContext();
        return (a.conflicts(b) || b.conflicts(a)) && (first.same(second) || second.same(first));
    }

    private static String owner(KeyMapping mapping, List<String> ids, Map<String, String> names) {
        String id = mapping.getName().toLowerCase(Locale.ROOT).replaceFirst("^(key\\.|keybind\\.)", "");
        if (id.startsWith("iris.") && names.containsKey("oculus")) return names.get("oculus");
        String category = mapping.getCategory().toLowerCase(Locale.ROOT).replaceFirst("^key\\.categories\\.", "");
        for (String mod : ids) {
            if (matchesOwner(id, mod) || matchesOwner(category, mod)) return names.get(mod);
        }
        return VANILLA_CATEGORIES.contains(category) && (id.indexOf('.') < 0 || id.startsWith("hotbar."))
                ? "Minecraft" : Component.translatable("gui.auram.input.other_mod").getString();
    }

    private static boolean matchesOwner(String text, String mod) {
        return text.equals(mod) || text.startsWith(mod + ".") || text.startsWith(mod + "_") || text.startsWith(mod + ":");
    }

    static Component keyText(BindingValue value) {
        if (!value.bound()) return Component.translatable("key.keyboard.unknown");
        try {
            var name = InputConstants.getKey(value.key()).getDisplayName();
            return value.modifier() == BindingValue.Modifier.NONE ? name
                    : Component.translatable("key.modifier." + value.modifier().name().toLowerCase(Locale.ROOT), name);
        } catch (IllegalArgumentException invalid) {
            return Component.literal(value.encode());
        }
    }
}
