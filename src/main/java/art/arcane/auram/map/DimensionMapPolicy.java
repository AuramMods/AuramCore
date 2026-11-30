package art.arcane.auram.map;

import art.arcane.auram.AuramConfig;
import art.arcane.auram.origin.ZeroDimension;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import java.util.List;

/** Forge syncs this policy to clients before they enter a server's world. */
public final class DimensionMapPolicy {
    public static final List<String> DEFAULT_BLOCKED = List.of("nomadictents:*", "compactmachines:compact_world");

    private DimensionMapPolicy() {}

    public static boolean blocked(Level level) {
        return level != null && blocked(level.dimension());
    }

    public static boolean blocked(ResourceKey<Level> dimension) {
        return blocked(dimension.location());
    }

    public static boolean blocked(ResourceLocation id) {
        if (id == null) return false;
        if (ZeroDimension.ID.equals(id)) return true;
        var rules = AuramConfig.SERVER_SPEC.isLoaded()
                ? AuramConfig.SERVER.blockedMapDimensions.get() : DEFAULT_BLOCKED;
        return matches(id, rules);
    }

    static boolean matches(ResourceLocation id, List<? extends String> rules) {
        if (id == null) return false;
        String exact = id.toString();
        String namespace = id.getNamespace() + ":*";
        for (String rule : rules) {
            if (rule.equals(exact) || rule.equals(namespace)) return true;
        }
        return false;
    }

    public static boolean validRule(Object value) {
        if (!(value instanceof String rule)) return false;
        int colon = rule.indexOf(':');
        if (colon <= 0 || colon == rule.length() - 1) return false;
        boolean wildcard = rule.length() == colon + 2 && rule.charAt(colon + 1) == '*';
        return ResourceLocation.tryParse(wildcard ? rule.substring(0, colon + 1) + "any" : rule) != null;
    }
}
