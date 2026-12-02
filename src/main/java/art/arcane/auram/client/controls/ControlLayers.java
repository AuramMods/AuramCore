package art.arcane.auram.client.controls;

import java.util.LinkedHashMap;
import java.util.Map;

final class ControlLayers {
    enum Source { BASE, AURAM, PLAYER }

    record Resolved(BindingValue value, Source source) {}

    private final Map<String, BindingValue> base = new LinkedHashMap<>();
    private final Map<String, BindingValue> auram = new LinkedHashMap<>();
    private final Map<String, BindingValue> player = new LinkedHashMap<>();

    void register(String id, BindingValue defaults) {
        base.putIfAbsent(id, defaults);
    }

    void replaceAuram(Map<String, BindingValue> values) {
        auram.clear();
        auram.putAll(values);
    }

    void replacePlayer(Map<String, BindingValue> values) {
        player.clear();
        player.putAll(values);
    }

    boolean editPlayer(String id, BindingValue value) {
        if (!value.bound()) return clearPlayer(id);
        return !value.equals(player.put(id, value));
    }

    boolean clearPlayer(String id) {
        return player.remove(id) != null;
    }

    Resolved resolve(String id) {
        var override = player.get(id);
        if (override != null) return new Resolved(override, Source.PLAYER);
        return inherit(id);
    }

    Resolved inherit(String id) {
        var override = auram.get(id);
        return override == null ? new Resolved(base.getOrDefault(id, BindingValue.UNBOUND), Source.BASE)
                : new Resolved(override, Source.AURAM);
    }

    Map<String, BindingValue> effective() {
        var values = new LinkedHashMap<String, BindingValue>();
        for (String id : base.keySet()) values.put(id, resolve(id).value());
        return Map.copyOf(values);
    }

    Map<String, BindingValue> player() {
        return Map.copyOf(player);
    }

    Map<String, BindingValue> auram() {
        return Map.copyOf(auram);
    }
}
