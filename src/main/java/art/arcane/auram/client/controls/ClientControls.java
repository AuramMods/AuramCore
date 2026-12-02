package art.arcane.auram.client.controls;

import art.arcane.auram.Auram;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class ClientControls {
    private static final ClientControls INSTANCE = new ClientControls();
    private static final Logger LOGGER = LogUtils.getLogger();
    private final ControlLayers layers = new ControlLayers();
    private final Map<String, KeyMapping> mappings = new LinkedHashMap<>();
    private final Set<KeyMapping> changed = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<KeyMapping> resetting = Collections.newSetFromMap(new IdentityHashMap<>());
    private Options options;
    private KeyMapping[] registered;
    private Path auramPath;
    private Path playerPath;
    private Map<String, BindingValue> startupLegacy;
    private ControlsProfiles.Numpad numpad = ControlsProfiles.Numpad.AUTO;
    private boolean applying;
    private boolean loading;
    private boolean sawKeypad;
    private long revision;

    static ClientControls get() {
        return INSTANCE;
    }

    private void initialize(Options options) {
        this.options = options;
        registerMappings();
        var directory = Minecraft.getInstance().gameDirectory.toPath();
        auramPath = directory.resolve("config/auramcontrols.json");
        playerPath = directory.resolve("playercontrols.json");
        layers.replaceAuram(ControlsProfiles.load(auramPath).profile().bindings());
        var player = ControlsProfiles.load(playerPath);
        if (player.existed()) {
            layers.replacePlayer(player.profile().bindings());
            numpad = player.profile().numpad();
        } else {
            var legacy = startupLegacy == null ? ControlsProfiles.legacy(directory.resolve("options.txt")) : startupLegacy;
            layers.importLegacy(legacy);
            savePlayer();
        }
        startupLegacy = null;
        applyAll();
    }

    private void registerMappings() {
        registered = options.keyMappings;
        mappings.clear();
        for (var mapping : registered) {
            mappings.put(mapping.getName(), mapping);
            layers.register(mapping.getName(), new BindingValue(mapping.getDefaultKey().getName(),
                    BindingValue.Modifier.valueOf(mapping.getDefaultKeyModifier().name())));
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var client = Minecraft.getInstance();
        if (INSTANCE.options == null && client.options != null) INSTANCE.initialize(client.options);
        INSTANCE.captureChanges();
        if (INSTANCE.options != null && INSTANCE.registered != INSTANCE.options.keyMappings) {
            INSTANCE.registerMappings();
            INSTANCE.applyAll();
        }
    }

    @SubscribeEvent
    public static void keyPressed(InputEvent.Key event) {
        if (event.getAction() == GLFW.GLFW_PRESS && event.getKey() >= GLFW.GLFW_KEY_KP_0
                && event.getKey() <= GLFW.GLFW_KEY_KP_EQUAL) INSTANCE.sawKeypad = true;
    }

    public static void beginLoad(Options options, Path path) {
        if (INSTANCE.options == null && INSTANCE.startupLegacy == null) INSTANCE.startupLegacy = ControlsProfiles.legacy(path);
        if (INSTANCE.options != options) return;
        INSTANCE.captureChanges();
        INSTANCE.loading = true;
    }

    public static void endLoad(Options options, boolean forgeReload) {
        var client = Minecraft.getInstance();
        if (INSTANCE.options == null && forgeReload && client != null && client.options == options) {
            INSTANCE.initialize(options);
        } else if (INSTANCE.options == options) {
            INSTANCE.loading = false;
            INSTANCE.registerMappings();
            INSTANCE.applyAll();
        }
    }

    public static void beforeSave(Options options) {
        if (INSTANCE.options == options) INSTANCE.captureChanges();
    }

    public static void nativeEdit(KeyMapping mapping) {
        var instance = INSTANCE;
        if (!instance.applying && !instance.loading && instance.mappings.get(mapping.getName()) == mapping) {
            instance.changed.add(mapping);
        }
    }

    // Forge's Reset button goes through IForgeKeyMapping.setToDefault. That is an inheritance action.
    public static boolean resetNative(KeyMapping mapping) {
        var instance = INSTANCE;
        if (instance.applying || instance.loading || instance.mappings.get(mapping.getName()) != mapping) return false;
        instance.changed.add(mapping);
        instance.resetting.add(mapping);
        instance.applying = true;
        try {
            applyValue(mapping, instance.layers.inherit(mapping.getName()).value());
        } finally {
            instance.applying = false;
        }
        return true;
    }

    private void captureChanges() {
        if (changed.isEmpty() || loading || applying) return;
        boolean dirty = false;
        for (var mapping : changed) {
            String id = mapping.getName();
            var value = current(mapping);
            if (resetting.remove(mapping)) dirty |= layers.clearPlayer(id);
            else if (!value.bound() || !value.equals(layers.resolve(id).value())) dirty |= layers.editPlayer(id, value);
        }
        changed.clear();
        applyAll();
        if (dirty) savePlayer();
    }

    void assign(String id, BindingValue value) {
        captureChanges();
        if (layers.editPlayer(id, value)) {
            applyAll();
            savePlayer();
        }
    }

    void clear(String id) {
        if (layers.clearPlayer(id)) {
            applyAll();
            savePlayer();
        }
    }

    private void savePlayer() {
        try {
            ControlsProfiles.save(playerPath, new ControlsProfiles.Profile(layers.player(), numpad));
        } catch (IOException ex) {
            LOGGER.error("Could not save player controls {}", playerPath, ex);
            var client = Minecraft.getInstance();
            if (client.gui != null) client.gui.getChat().addMessage(Component.translatable("gui.auram.input.save_failed"));
        }
    }

    static BindingValue current(KeyMapping mapping) {
        return new BindingValue(mapping.saveString(), BindingValue.Modifier.valueOf(mapping.getKeyModifier().name()));
    }

    private void applyAll() {
        applying = true;
        try {
            boolean rebuild = false;
            for (var entry : mappings.entrySet()) {
                var value = layers.resolve(entry.getKey()).value();
                var mapping = entry.getValue();
                if (!value.equals(current(mapping))) {
                    try {
                        applyValue(mapping, value);
                        rebuild = true;
                    } catch (IllegalArgumentException invalidKey) {
                        LOGGER.warn("Cannot apply input {} for binding {}", value.encode(), entry.getKey());
                    }
                }
            }
            if (rebuild) KeyMapping.resetMapping();
            revision++;
        } finally {
            applying = false;
        }
    }

    private static void applyValue(KeyMapping mapping, BindingValue value) {
        mapping.setKeyModifierAndCode(KeyModifier.valueOf(value.modifier().name()), InputConstants.getKey(value.key()));
    }

    Map<String, KeyMapping> mappings() { return Collections.unmodifiableMap(mappings); }
    ControlLayers layers() { return layers; }
    long revision() { return revision; }
    ControlsProfiles.Numpad numpad() { return numpad; }
    boolean sawKeypad() { return sawKeypad; }

    ControlsExport previewExport(ControlsExport.Mode mode) throws IOException {
        captureChanges();
        return ControlsExport.preview(mode, exportProfile(mode), auramPath);
    }

    boolean applyExport(ControlsExport preview) throws IOException {
        captureChanges();
        if (!preview.stillCurrent(exportProfile(preview.mode()), auramPath)) return false;
        ControlsProfiles.save(auramPath, preview.profile());
        layers.replaceAuram(preview.profile().bindings());
        applyAll();
        return true;
    }

    private ControlsProfiles.Profile exportProfile(ControlsExport.Mode mode) {
        return mode == ControlsExport.Mode.PLAYER ? new ControlsProfiles.Profile(layers.player(), numpad)
                : new ControlsProfiles.Profile(layers.effective(), ControlsProfiles.Numpad.AUTO);
    }

    void setNumpad(ControlsProfiles.Numpad setting) {
        numpad = setting;
        savePlayer();
    }
}
