package art.arcane.auram.emc.core;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Registry entries, tags and item facts the reader needs, independent of Minecraft classes. */
public final class RegistryIndex {
    public final Set<String> items = new HashSet<>();
    public final Set<String> fluids = new HashSet<>();
    /** chemical kind (gas, infuse_type, pigment, slurry) to ids */
    public final Map<String, Set<String>> chemicals = new HashMap<>();
    public final Map<String, List<String>> itemTags = new HashMap<>();
    public final Map<String, List<String>> fluidTags = new HashMap<>();
    /** chemical kind to tag to members */
    public final Map<String, Map<String, List<String>>> chemicalTags = new HashMap<>();
    public final Map<String, Integer> burnTicks = new HashMap<>();
    public final Map<String, String> remainders = new HashMap<>();
    public final Map<String, String> bucketFluids = new HashMap<>();
    public final Map<String, String> blockItems = new HashMap<>();
    public final Set<String> damageable = new HashSet<>();
    public final Map<String, List<String>> blockTags = new HashMap<>();

    public List<String> itemTag(String tag) {
        return itemTags.getOrDefault(tag, List.of());
    }

    public List<String> fluidTag(String tag) {
        return fluidTags.getOrDefault(tag, List.of());
    }

    public List<String> chemicalTag(String kind, String tag) {
        return chemicalTags.getOrDefault(kind, Map.of()).getOrDefault(tag, List.of());
    }
}
