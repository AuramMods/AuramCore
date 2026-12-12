package art.arcane.auram.map;

import art.arcane.auram.AuramConfig;
import art.arcane.auram.origin.ZeroDimension;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.event.config.ModConfigEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Forge syncs this policy to clients before they enter a server's world. */
public final class DimensionMapPolicy {
    public static final List<String> DEFAULT_BLOCKED = List.of("nomadictents:*", "compactmachines:compact_world");
    private static final Rules DEFAULTS = Rules.compile(DEFAULT_BLOCKED);
    private static volatile Rules active = DEFAULTS;

    private DimensionMapPolicy() {}

    public static void onConfig(ModConfigEvent event) {
        if (event.getConfig().getSpec() != AuramConfig.SERVER_SPEC) return;
        active = event instanceof ModConfigEvent.Unloading ? DEFAULTS
                : Rules.compile(AuramConfig.SERVER.blockedMapDimensions.get());
    }

    public static boolean blocked(Level level) {
        return level != null && blocked(level.dimension());
    }

    public static boolean blocked(ResourceKey<Level> dimension) {
        return blocked(dimension.location());
    }

    public static boolean blocked(ResourceLocation id) {
        if (id == null) return false;
        if (ZeroDimension.ID.equals(id)) return true;
        return active.matches(id);
    }

    record Rules(Set<ResourceLocation> exact, Set<String> namespaces) {
        static Rules compile(List<? extends String> rules) {
            var exact = new HashSet<ResourceLocation>();
            var namespaces = new HashSet<String>();
            for (String rule : rules) {
                if (rule.endsWith(":*")) {
                    namespaces.add(rule.substring(0, rule.length() - 2));
                } else {
                    var id = ResourceLocation.tryParse(rule);
                    if (id != null && rule.equals(id.toString())) exact.add(id);
                }
            }
            return new Rules(Set.copyOf(exact), Set.copyOf(namespaces));
        }

        boolean matches(ResourceLocation id) {
            return namespaces.contains(id.getNamespace()) || exact.contains(id);
        }
    }

    public static boolean validRule(Object value) {
        if (!(value instanceof String rule)) return false;
        int colon = rule.indexOf(':');
        if (colon <= 0 || colon == rule.length() - 1) return false;
        boolean wildcard = rule.length() == colon + 2 && rule.charAt(colon + 1) == '*';
        return ResourceLocation.tryParse(wildcard ? rule.substring(0, colon + 1) + "any" : rule) != null;
    }
}
