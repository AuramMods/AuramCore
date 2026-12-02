package art.arcane.auram.client.controls;

/** Uses Minecraft's options.txt key names and Forge's modifier names. */
record BindingValue(String key, Modifier modifier) {
    static final BindingValue UNBOUND = new BindingValue("key.keyboard.unknown", Modifier.NONE);

    enum Modifier { NONE, SHIFT, CONTROL, ALT }

    BindingValue {
        if (!key.matches("(?:key\\.(?:keyboard|mouse)|scancode)\\.[a-z0-9._-]+")) {
            throw new IllegalArgumentException("Invalid key name " + key);
        }
        if (key.equals(UNBOUND_KEY)) modifier = Modifier.NONE;
    }

    private static final String UNBOUND_KEY = "key.keyboard.unknown";

    static BindingValue parse(String value) {
        int separator = value.indexOf(':');
        return separator < 0 ? new BindingValue(value, Modifier.NONE)
                : new BindingValue(value.substring(0, separator), Modifier.valueOf(value.substring(separator + 1)));
    }

    boolean bound() {
        return !key.equals(UNBOUND_KEY);
    }

    String encode() {
        return modifier == Modifier.NONE ? key : key + ":" + modifier.name();
    }
}
