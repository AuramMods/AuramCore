package art.arcane.auram.smoke;

import art.arcane.auram.client.controls.InputControlsScreen;
import art.arcane.auram.client.menu.SettingsViewport;
import art.arcane.auram.origin.OriginApi;
import art.arcane.auram.origin.ZeroDimension;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.lwjgl.glfw.GLFW.*;

@Mod.EventBusSubscriber(modid = "auram_patch_smoke", value = Dist.CLIENT)
public final class ControlsClientSmoke {
    private static final Path AUTHOR = Path.of("config/auramcontrols.json");
    private static final Path PLAYER = Path.of("playercontrols.json");
    private static final String ACTION = "key.pickItem";
    private static final List<String> checks = new ArrayList<>();
    private static final boolean REMOTE = Boolean.getBoolean("auram.smoke.controlsRemote");
    private static final boolean RESTART = Boolean.getBoolean("auram.smoke.controlsRestart");
    private static int phase;
    private static int ticks;
    private static Screen system;
    private static InputControlsScreen input;
    private static SettingsViewport viewport;
    private static String authorBefore;
    private static String playerBeforeExport;
    private static String screenshot;
    private static boolean resized;
    private static boolean capturedKeyboard;

    private ControlsClientSmoke() {}

    @Mod.EventBusSubscriber(modid = "auram_patch_smoke", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class RestartRegistration {
        @SubscribeEvent
        public static void register(RegisterKeyMappingsEvent event) {
            if (RESTART) event.register(new KeyMapping("qa.absent", GLFW.GLFW_KEY_UNKNOWN, "key.categories.misc"));
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (!"controls".equals(System.getProperty("auram.smoke")) || event.phase != TickEvent.Phase.END || phase < 0) return;
        Minecraft client = Minecraft.getInstance();
        if (client.getOverlay() != null) return;
        try {
            if (phase == 0 && client.level == null) {
                if (client.screen == null || ++ticks < 12) return;
                if (REMOTE) {
                    String address = System.getProperty("auram.smoke.controlsRemoteAddress");
                    phase = 1;
                    ConnectScreen.startConnecting(client.screen, client, ServerAddress.parseString(address),
                            new ServerData("Auram Controls QA", address, false), false);
                    return;
                }
                check(GLFW.glfwGetWindowAttrib(client.getWindow().getWindow(), GLFW_VISIBLE) == GLFW_FALSE, "hidden window");
                if (RESTART) {
                    check(value(client, ACTION).equals("key.mouse.5:ALT"), "personal mouse chord survives restart");
                    check(value(client, "key.drop").equals("key.keyboard.f8"), "updated pack layer supplies new default");
                    check(bindings(PLAYER).get("qa.absent").getAsString().equals("scancode.82"), "absent action survived restart");
                    check(value(client, "qa.absent").equals("scancode.82"), "reinstalled action receives its saved input");
                    finish(client);
                    return;
                }
                verifyEffective(client);
                phase = 1;
                var settings = new LevelSettings("Auram Controls QA", GameType.SURVIVAL, false,
                        Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
                if (Files.exists(Path.of("saves/auram-controls-qa/level.dat"))) {
                    client.createWorldOpenFlows().loadLevel(client.screen, "auram-controls-qa");
                    return;
                }
                client.createWorldOpenFlows().createFreshLevel("auram-controls-qa", settings,
                        new WorldOptions(104729L, false, false), access -> access.registryOrThrow(Registries.WORLD_PRESET)
                                .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
                return;
            }
            if (client.player == null || client.level == null) return;
            if (REMOTE) {
                if (++ticks < 60) return;
                check(client.getSingleplayerServer() == null, "connected to a multiplayer server");
                String original = Files.readString(AUTHOR);
                check(ClientCommandHandler.runCommand("auram bindings player -> auram"), "player command parsed on multiplayer");
                check(ClientCommandHandler.runCommand("auram bindings base -> auram"), "effective command parsed on multiplayer");
                check(!dialog(client) && original.equals(Files.readString(AUTHOR)), "multiplayer rejects both exports without a write");
                finish(client);
                return;
            }
            if (phase == 0) phase = 1;
            if (phase == 1 && client.screen == null) {
                check(GLFW.glfwGetWindowAttrib(client.getWindow().getWindow(), GLFW_VISIBLE) == GLFW_FALSE
                        && GLFW.glfwGetWindowAttrib(client.getWindow().getWindow(), GLFW_FOCUSED) == GLFW_FALSE, "client stayed hidden and unfocused");
                verifyEffective(client);
                nativeEdits(client);
                openInput(client);
                phase = 2;
                ticks = 0;
            } else if (phase == 2 && ++ticks >= 12) {
                if (!capturedKeyboard) {
                    capturedKeyboard = true;
                    screenshot = "01-keyboard";
                    return;
                }
                if (screenshot != null) return;
                var numpad = invoke(input, "numpadButton");
                click((int) invoke(numpad, "x") + 5, (int) invoke(numpad, "y") + 5);
                check((boolean) invoke(invoke(input, "keyboardArea"), "numpad"), "Show displays the numpad");
                click((int) invoke(numpad, "x") + 5, (int) invoke(numpad, "y") + 5);
                check(!(boolean) invoke(invoke(input, "keyboardArea"), "numpad"), "Hide removes the numpad");
                click((int) invoke(numpad, "x") + 5, (int) invoke(numpad, "y") + 5);
                keyboardKey("K");
                check(input.hasOverlay(), "keyboard key opens assignments");
                phase = 3;
                ticks = 0;
            } else if (phase == 3 && ++ticks >= 13) {
                search(input, "panelSearch", ACTION);
                int left = (int) invoke(input, "panelLeft");
                click(left + 18, 101);
                check(value(client, ACTION).equals("key.keyboard.k"), "panel checkbox assigns the selected key");
                click(left + 18, 101);
                check(!value(client, ACTION).equals("key.keyboard.k"), "panel checkbox clears and inherits the prior key");
                screenshot = "02-key-panel";
                phase = 4;
            } else if (phase == 4 && screenshot == null) {
                click(5, 40);
                check(!input.hasOverlay(), "outside click dismisses the panel");
                keyboardKey("K");
                check(input.hasOverlay(), "key can reopen the panel");
                press(client, GLFW_KEY_ESCAPE, 0);
                check(!input.hasOverlay() && client.screen == system, "Escape closes panel before leaving Input");
                click(105, 12);
                var table = field(input, "bindings");
                search(table, "search", ACTION);
                click(20, 64);
                check((boolean) field(table, "groupByKey"), "Bindings groups by key");
                click(20, 64);
                check(!(boolean) field(table, "groupByKey"), "Bindings groups by mod");
                click(278, 64);
                check(!((List<?>) invoke(table, "rows")).isEmpty(), "Bound filter finds the searched action");
                click(352, 64);
                check(((List<?>) invoke(table, "rows")).isEmpty(), "Unbound filter hides the searched bound action");
                click(148, 64);
                click(180, 110);
                check(input.captureInProgress(), "Bindings row starts native capture");
                press(client, GLFW_KEY_F8, GLFW_MOD_SHIFT);
                check(value(client, ACTION).equals("key.keyboard.f8:SHIFT"), "captures a key with a Forge modifier");
                var conflict = mapping(client, "key.smoothCamera");
                conflict.setKeyModifierAndCode(KeyModifier.SHIFT, InputConstants.Type.KEYSYM.getOrCreate(GLFW_KEY_F8));
                client.options.save();
                click(220, 64);
                check(!((List<?>) invoke(table, "rows")).isEmpty(), "Conflicts filter finds the conflicting chord");
                conflict.setToDefault();
                client.options.save();
                click(148, 64);
                click(180, 110);
                press(client, GLFW_KEY_ESCAPE, 0);
                check(!input.captureInProgress() && value(client, ACTION).equals("key.keyboard.f8:SHIFT"), "Escape cancels capture and preserves the chord");
                click(180, 110);
                press(client, GLFW_KEY_F11, 0);
                check(value(client, ACTION).equals("key.keyboard.f11") && !client.getWindow().isFullscreen(), "can bind F11 without triggering fullscreen");
                click(180, 110);
                system.mouseClicked(viewport.screenX(180), viewport.screenY(110), GLFW_MOUSE_BUTTON_5);
                check(value(client, ACTION).equals("key.mouse.5"), "captures a native mouse button");
                screenshot = "03-bindings";
                phase = 5;
            } else if (phase == 5 && screenshot == null) {
                click(188, 12);
                mouse(client);
                screenshot = "04-mouse";
                phase = 6;
                ticks = 0;
            } else if (phase == 6 && screenshot == null) {
                if (!resized) {
                    resized = true;
                    client.options.guiScale().set(2);
                    GLFW.glfwSetWindowSize(client.getWindow().getWindow(), 854, 480);
                    return;
                }
                if (++ticks < 12) return;
                viewport = (SettingsViewport) field(system, "viewport");
                check(viewport.width() + viewport.x() == system.width && viewport.height() + viewport.y() == system.height,
                        "Input viewport keeps its right and bottom edges after GUI scale and resize");
                press(client, GLFW_KEY_ESCAPE, 0);
                check(client.screen == system && field(system, "pane") == null, "Escape from Input returns to System");
                if (ZeroDimension.contains(client.level)) {
                    leaveOrigin(client);
                    phase = 11;
                    ticks = 0;
                    return;
                }
                exerciseInventory(client);
            } else if (phase == 11 && !ZeroDimension.contains(client.level) && ++ticks >= 12) {
                client.setScreen(new PauseScreen(true));
                exerciseInventory(client);
            } else if (phase == 7 && ++ticks >= 14) {
                check(client.screen instanceof InventoryScreen, "vanilla E opens inventory through native dispatch");
                client.setScreen(null);
                if (ModList.get().isLoaded("adapt") && ModList.get().isLoaded("ftbquests") && ModList.get().isLoaded("oculus")) {
                    ticks = 0;
                    phase = 70;
                } else beginExport(client);
            } else if (phase == 70) {
                if (!adaptReady()) {
                    if (++ticks >= 300) throw new AssertionError("Adapt never negotiated the Skills capability");
                    return;
                }
                check(value(client, "key.adapt.open_skills").equals("key.keyboard.k"), "Adapt registered K");
                check(value(client, "key.ftbquests.quests").equals("key.keyboard.j"), "FTB Quests registered J");
                check(value(client, "iris.keybind.reload").equals("key.keyboard.keypad.subtract"), "Oculus registered Numpad Minus");
                press(client, GLFW_KEY_K, 0);
                ticks = 0;
                phase = 71;
            } else if (phase == 71) {
                String name = client.screen == null ? "" : client.screen.getClass().getName().toLowerCase(java.util.Locale.ROOT);
                if (!name.contains("adapt")) {
                    if (++ticks >= 300) throw new AssertionError("K did not open Adapt Skills. Screen: " + name);
                    return;
                }
                checks.add("K opens Adapt Skills through its normal binding");
                client.setScreen(null);
                ticks = 0;
                phase = 72;
            } else if (phase == 72) {
                if (++ticks == 2) press(client, GLFW_KEY_J, 0);
                if (!journalOpen(client)) {
                    if (ticks >= 300) throw new AssertionError("J did not open the FTB Quests Journal. Screen: " + client.screen);
                    return;
                }
                checks.add("J opens the FTB Quests Journal through its normal binding");
                client.setScreen(null);
                ticks = 0;
                phase = 73;
            } else if (phase == 73) {
                if (++ticks == 2) press(client, GLFW_KEY_KP_SUBTRACT, 0);
                if (ticks % 10 != 0) return;
                if (!Files.readString(Path.of("logs/latest.log")).contains("Shaders Reloaded!")) {
                    if (ticks >= 300) throw new AssertionError("Numpad Minus did not dispatch Oculus shader reload");
                    return;
                }
                checks.add("Numpad Minus dispatches Oculus shader reload");
                beginExport(client);
            } else if (phase == 8 && dialog(client)) {
                client.screen.onClose();
                check(authorBefore.equals(Files.readString(AUTHOR)), "cancel preserves author file");
                check(ClientCommandHandler.runCommand("auram bindings player -> auram"), "player export opens again");
                phase = 9;
            } else if (phase == 9 && dialog(client)) {
                confirm(client);
                check(bindings(AUTHOR).equals(bindings(PLAYER)), "player export replaces the author layer with the sparse profile");
                check(Files.readString(authorBackup()).equals(authorBefore), "previous Auram layer backed up");
                authorBefore = Files.readString(AUTHOR);
                check(ClientCommandHandler.runCommand("auram bindings base -> auram"), "effective command parses");
                phase = 10;
            } else if (phase == 10 && dialog(client)) {
                client.screen.onClose();
                check(authorBefore.equals(Files.readString(AUTHOR)), "canceling the effective export preserves the author file");
                check(ClientCommandHandler.runCommand("auram bindings base -> auram"), "effective export opens again");
                phase = 12;
            } else if (phase == 12 && dialog(client)) {
                int expected = client.options.keyMappings.length;
                confirm(client);
                var written = bindings(AUTHOR);
                check(written.size() == expected, "effective export covers all registered bindings");
                check(written.entrySet().stream().anyMatch(entry -> entry.getValue().getAsString().equals("key.keyboard.unknown")), "effective export explicitly writes unbound values");
                check(playerBeforeExport.equals(Files.readString(PLAYER)), "both exports leave the player file byte-for-byte intact");
                finish(client);
            }
        } catch (Throwable failure) {
            failure.printStackTrace();
            try { Files.writeString(Path.of("controls-failed.txt"), "phase=" + phase + "\n" + failure + "\n" + String.join("\n", checks)); }
            catch (Exception ignored) { }
            phase = -1;
            client.stop();
        }
    }

    private static void beginExport(Minecraft client) throws Exception {
        authorBefore = Files.readString(AUTHOR);
        mapping(client, ACTION).setKeyModifierAndCode(KeyModifier.ALT, InputConstants.Type.MOUSE.getOrCreate(GLFW_MOUSE_BUTTON_5));
        client.options.save();
        playerBeforeExport = Files.readString(PLAYER);
        check(ClientCommandHandler.runCommand("auram bindings player -> auram"), "player command parses");
        phase = 8;
    }

    private static void exerciseInventory(Minecraft client) {
        press(client, GLFW_KEY_ESCAPE, 0);
        check(client.screen == null, "next Escape returns to the game");
        press(client, GLFW_KEY_E, 0);
        phase = 7;
        ticks = 0;
    }

    private static boolean adaptReady() throws ReflectiveOperationException {
        var type = Class.forName("art.arcane.adapt.client.AdaptClient");
        Object instance = type.getMethod("instance").invoke(null);
        if (instance == null) return false;
        Object net = type.getMethod("net").invoke(instance);
        Object state = net.getClass().getMethod("state").invoke(net);
        return (boolean) state.getClass().getMethod("has", int.class).invoke(state, 1);
    }

    private static boolean journalOpen(Minecraft client) throws ReflectiveOperationException {
        if (client.screen == null) return false;
        var wrapper = Class.forName("dev.ftb.mods.ftblibrary.ui.ScreenWrapper");
        if (!wrapper.isInstance(client.screen)) return false;
        Object gui = wrapper.getMethod("getGui").invoke(client.screen);
        return gui != null && gui.getClass().getName().equals("dev.ftb.mods.ftbquests.client.gui.quests.QuestScreen");
    }

    private static void leaveOrigin(Minecraft client) throws Exception {
        var server = client.getSingleplayerServer();
        var id = client.player.getUUID();
        var select = OriginApi.class.getDeclaredMethod("select", ServerPlayer.class, ResourceLocation.class);
        select.setAccessible(true);
        server.execute(() -> {
            var player = server.getPlayerList().getPlayer(id);
            if (player == null) return;
            try {
                select.invoke(null, player, OriginApi.KITCHEN_SINK);
                var level = server.overworld();
                var spawn = level.getSharedSpawnPos();
                player.teleportTo(level, spawn.getX() + 0.5, spawn.getY() + 1, spawn.getZ() + 0.5, 0, 0);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Could not prepare the disposable origin", ex);
            }
        });
    }

    @SubscribeEvent
    public static void capture(TickEvent.RenderTickEvent event) throws Exception {
        if (screenshot == null || event.phase != TickEvent.Phase.END) return;
        try (var image = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) {
            image.writeToFile(Path.of(screenshot + ".png"));
        }
        screenshot = null;
    }

    private static void verifyEffective(Minecraft client) throws Exception {
        if (!Files.exists(PLAYER)) throw new AssertionError("migration did not write the player profile");
        var expected = bindings(AUTHOR);
        var player = bindings(PLAYER);
        for (var mapping : client.options.keyMappings) {
            String id = mapping.getName();
            var saved = player.has(id) ? player.get(id) : expected.get(id);
            if (saved != null && !saved.getAsString().equals(value(mapping))) throw new AssertionError(id + " differs: " + value(mapping));
        }
        checks.add("native mappings matched layered profile for " + client.options.keyMappings.length + " registered actions");
    }

    private static void nativeEdits(Minecraft client) throws Exception {
        var mapping = mapping(client, ACTION);
        String fallback = value(mapping);
        client.options.setKey(mapping, InputConstants.Type.KEYSYM.getOrCreate(GLFW_KEY_F9));
        check(bindings(PLAYER).get(ACTION).getAsString().equals("key.keyboard.f9"), "native Options edit writes Player");
        mapping.setKeyModifierAndCode(KeyModifier.SHIFT, InputConstants.Type.MOUSE.getOrCreate(GLFW_MOUSE_BUTTON_5));
        client.options.save();
        check(bindings(PLAYER).get(ACTION).getAsString().equals("key.mouse.5:SHIFT"), "native mod edits preserve mouse and modifier");
        client.options.load(true);
        check(value(mapping).equals("key.mouse.5:SHIFT"), "Forge options reload preserves Player override");
        mapping.setKeyModifierAndCode(KeyModifier.NONE, InputConstants.UNKNOWN);
        client.options.save();
        check(!bindings(PLAYER).has(ACTION) && value(mapping).equals(fallback), "native unbind returns to the pack fallback");
        client.options.setKey(mapping, InputConstants.Type.KEYSYM.getOrCreate(GLFW_KEY_F9));
        mapping.setToDefault();
        client.options.setKey(mapping, mapping.getDefaultKey());
        check(!bindings(PLAYER).has(ACTION) && value(mapping).equals(fallback), "Forge Reset clears the player override");
    }

    private static void openInput(Minecraft client) throws Exception {
        client.setScreen(new PauseScreen(true));
        system = client.screen;
        check(system.getClass().getSimpleName().equals("AuramSystemScreen"), "normal pause opens System");
        var settings = system.children().stream().filter(widget -> widget instanceof AbstractWidget w && w.getMessage().getString().equals("Input"))
                .map(widget -> (AbstractWidget) widget).findFirst().orElseThrow();
        system.mouseClicked(settings.getX() + 3, settings.getY() + 3, GLFW_MOUSE_BUTTON_LEFT);
        input = (InputControlsScreen) field(system, "pane");
        viewport = (SettingsViewport) field(system, "viewport");
        check(input != null && viewport.x() > 0, "Input is embedded next to the System rail");
    }

    private static void keyboardKey(String label) throws Exception {
        Class<?> layout = Class.forName("art.arcane.auram.client.controls.KeyboardLayout");
        Method keys = layout.getDeclaredMethod("keys");
        keys.setAccessible(true);
        for (var key : (List<?>) keys.invoke(null)) {
            if (!invoke(key, "label").equals(label)) continue;
            var area = invoke(input, "keyboardArea");
            Method position = area.getClass().getDeclaredMethod("position", key.getClass());
            position.setAccessible(true);
            var rect = position.invoke(area, key);
            click((int) invoke(rect, "x") + 4, (int) invoke(rect, "y") + 4);
            return;
        }
        throw new AssertionError("missing fixture key " + label);
    }

    private static void mouse(Minecraft client) throws Exception {
        var options = client.options;
        var model = field(input, "mouse");
        var rows = (List<?>) invoke(model, "widgets");
        var values = new ArrayList<>(List.of(options.sensitivity(), options.invertYMouse(), options.mouseWheelSensitivity(),
                options.discreteMouseScroll(), options.touchscreen()));
        if (InputConstants.isRawMouseInputSupported()) values.add(options.rawMouseInput());
        check(rows.size() == values.size(), "Mouse preserves the native platform option count");
        for (int index = 0; index < rows.size(); index++) {
            var widget = (AbstractWidget) rows.get(index);
            var value = values.get(index);
            Object before = value.get();
            click(widget.getX() + 13, widget.getY() + 8);
            system.mouseReleased(viewport.screenX(widget.getX() + 13), viewport.screenY(widget.getY() + 8), GLFW_MOUSE_BUTTON_LEFT);
            check(!before.equals(value.get()), "sets " + value);
        }
    }

    private static void search(Object owner, String name, String value) throws Exception {
        ((EditBox) field(owner, name)).setValue(value);
    }

    private static void click(int x, int y) {
        system.mouseClicked(viewport.screenX(x), viewport.screenY(y), GLFW_MOUSE_BUTTON_LEFT);
    }

    private static void press(Minecraft client, int key, int modifiers) {
        long window = client.getWindow().getWindow();
        client.keyboardHandler.keyPress(window, key, 0, GLFW_PRESS, modifiers);
        client.keyboardHandler.keyPress(window, key, 0, GLFW_RELEASE, 0);
    }

    private static boolean dialog(Minecraft client) {
        return client.screen != null && client.screen.getClass().getSimpleName().equals("ControlsExportScreen");
    }

    private static void confirm(Minecraft client) {
        Screen dialog = client.screen;
        dialog.mouseClicked(dialog.width / 2 + 15, dialog.height - 25, GLFW_MOUSE_BUTTON_LEFT);
    }

    private static JsonObject bindings(Path path) throws Exception {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject().getAsJsonObject("bindings");
    }

    private static Path authorBackup() { return AUTHOR.resolveSibling("auramcontrols.json.backup"); }

    private static KeyMapping mapping(Minecraft client, String id) {
        return Arrays.stream(client.options.keyMappings).filter(mapping -> mapping.getName().equals(id)).findFirst().orElseThrow();
    }

    private static String value(Minecraft client, String id) { return value(mapping(client, id)); }
    private static String value(KeyMapping map) {
        return map.saveString() + (map.getKeyModifier() == KeyModifier.NONE ? "" : ":" + map.getKeyModifier().name());
    }

    private static Object field(Object object, String name) throws Exception {
        var field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
    }

    private static Object invoke(Object object, String name) throws Exception {
        var method = object.getClass().getDeclaredMethod(name);
        method.setAccessible(true);
        return method.invoke(object);
    }

    private static void check(boolean passed, String description) {
        if (!passed) throw new AssertionError(description);
        checks.add(description);
    }

    private static void finish(Minecraft client) throws Exception {
        Files.write(Path.of("controls-pass.txt"), checks);
        phase = -1;
        client.stop();
    }
}
