package art.arcane.auram.client.controls;

import art.arcane.auram.client.settings.SettingsList;
import art.arcane.auram.client.settings.SettingsSearchBox;
import art.arcane.auram.client.settings.SettingsTabs;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class InputControlsScreen extends Screen {
    static final String TEXT = "gui.auram.input.";
    static final int HEADER = SettingsTabs.HEIGHT;
    static final int TEXT_COLOR = SettingsTabs.TEXT;
    static final int MUTED = SettingsTabs.MUTED;
    static final int ACCENT = SettingsTabs.ACCENT;
    static final int CONFLICT = 0xffffad66;
    static final int ACCENT_FILL = SettingsTabs.SELECTED;
    private static final int PANEL_TOP = 25;
    private static final int ROWS_TOP = 96;
    private static final int ROW = 21;
    private static final int MARGIN = 10;

    private final ClientControls controls = ClientControls.get();
    private final ControlCatalog catalog = new ControlCatalog(controls);
    private final BindingsTable bindings = new BindingsTable(this, catalog, controls);
    private Tab tab = Tab.KEYBOARD;
    private final SettingsTabs tabs = new SettingsTabs(Arrays.stream(Tab.values())
            .<Component>map(item -> Component.translatable(TEXT + item.name().toLowerCase(Locale.ROOT))).toList());
    private SettingsList mouse;
    private EditBox panelSearch;
    private String capture;
    private InputConstants.Key heldModifier;
    private KeyboardLayout.Key selected;
    private BindingValue.Modifier panelModifier = BindingValue.Modifier.NONE;
    private boolean panelOpen;
    private long panelChanged = -500;
    private float panelFrom;
    private int panelScroll;
    private String panelQuery = "";
    private long panelRevision = -1;
    private List<ControlCatalog.Action> panelActions = List.of();

    private enum Tab { KEYBOARD, BINDINGS, MOUSE }

    public InputControlsScreen() {
        super(Component.translatable(TEXT + "title"));
    }

    @Override
    protected void init() {
        addRenderableWidget(bindings.init(tabs.search(font, width, Component.translatable(TEXT + "search"))));
        mouse = addWidget(new SettingsList(minecraft, tabs, width, height - 4, MouseControls.rows(minecraft),
                Component.translatable("gui.auram.settings.search"), mouse == null ? "" : mouse.query()));
        updateTabWidgets();
        panelSearch = new SettingsSearchBox(font, 0, 68, panelWidth() - 20, 18, Component.translatable(TEXT + "search"));
        panelSearch.setValue(panelQuery);
        panelSearch.setResponder(query -> {
            panelQuery = query;
            panelScroll = 0;
            panelRevision = -1;
        });
        addWidget(panelSearch);
        updatePanelInput();
    }

    public boolean captureInProgress() { return capture != null; }

    public boolean hasOverlay() { return panelOpen || capture != null; }

    public boolean editingText() {
        return panelOpen && panelSearch != null && panelSearch.isFocused() || bindings.editingText()
                || tab == Tab.MOUSE && mouse.getFocused() instanceof EditBox;
    }

    public boolean back() {
        if (capture != null) {
            finishCapture(null, BindingValue.Modifier.NONE);
            return true;
        }
        if (!panelOpen) return false;
        closePanel();
        return true;
    }

    @Override
    public void tick() {
        panelSearch.tick();
        bindings.tick();
        if (tab == Tab.MOUSE) mouse.tick();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        updatePanelInput();
        tabs.render(graphics, font, width, hasOverlay() ? -1 : mouseX, mouseY);
        List<Component> tooltip = List.of();
        var settingsTooltip = List.<FormattedCharSequence>of();
        switch (tab) {
            case KEYBOARD -> {
                boolean overlay = panelProgress() > 0 && selected != null;
                if (overlay) graphics.enableScissor(0, HEADER, panelLeft(), height);
                try {
                    tooltip = renderKeyboard(graphics, mouseX, mouseY);
                } finally {
                    if (overlay) graphics.disableScissor();
                }
                if (overlay) {
                    var rowTooltip = renderPanelAboveKeyboard(graphics, mouseX, mouseY, partialTick);
                    if (panelOpen) tooltip = rowTooltip;
                }
            }
            case BINDINGS -> tooltip = bindings.render(graphics, font, mouseX, mouseY, capture);
            case MOUSE -> settingsTooltip = mouse.render(graphics, mouseX, mouseY, partialTick);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        tabs.fade(graphics, width, height);
        if (!tooltip.isEmpty()) graphics.renderComponentTooltip(font, tooltip, mouseX, mouseY);
        if (!settingsTooltip.isEmpty()) graphics.renderTooltip(font, settingsTooltip, mouseX, mouseY);
    }

    private void selectTab(Tab next) {
        if (next == tab) return;
        setFocused(null);
        tab = next;
        tabs.select(next.ordinal());
        updateTabWidgets();
    }

    private void updateTabWidgets() {
        bindings.visible(tab == Tab.BINDINGS && capture == null);
        mouse.active(tab == Tab.MOUSE);
    }

    private List<Component> renderKeyboard(GuiGraphics graphics, int mouseX, int mouseY) {
        var area = keyboardArea();
        List<Component> tooltip = List.of();
        for (var key : KeyboardLayout.keys()) {
            if (key.keypad() && !area.numpad()) continue;
            var rect = area.position(key);
            boolean hover = !panelOpen && rect.contains(mouseX, mouseY);
            var actions = catalog.forKey(key.name());
            boolean conflicts = actions.stream().anyMatch(action -> !action.conflicts().isEmpty());
            int edge = conflicts ? CONFLICT : actions.isEmpty() ? 0xff34535f : 0xff508693;
            if (hover || selected == key && panelOpen) edge = conflicts ? CONFLICT : ACCENT;
            if (hover || !actions.isEmpty()) graphics.fill(rect.x(), rect.y(), rect.right(), rect.bottom(), conflicts ? 0xff4a3227 : ACCENT_FILL);
            graphics.renderOutline(rect.x(), rect.y(), rect.w(), rect.h(), edge);
            int labelWidth = Math.max(1, font.width(key.label()));
            float scale = Math.min(1, Math.max(1, rect.w() - 3) / (float) labelWidth);
            var pose = graphics.pose();
            pose.pushPose();
            pose.translate(rect.x() + rect.w() / 2f, rect.y() + (rect.h() - font.lineHeight * scale) / 2, 0);
            pose.scale(scale, scale, 1);
            graphics.drawCenteredString(font, key.label(), 0, 0, actions.isEmpty() ? MUTED : conflicts ? CONFLICT : TEXT_COLOR);
            pose.popPose();
            if (hover) tooltip = keyTooltip(key, actions);
        }
        var button = numpadButton();
        paintButton(graphics, button.x(), button.y(), button.w(), button.h(),
                Component.translatable(TEXT + "numpad", modeName()), false, !panelOpen && button.contains(mouseX, mouseY));
        return tooltip;
    }

    private List<Component> renderPanelAboveKeyboard(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.flush();
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(0, 0, 100);
        try {
            var tooltip = renderPanel(graphics, mouseX, mouseY);
            panelSearch.render(graphics, mouseX, mouseY, partialTick);
            int fade = Math.round(145 * (1 - panelProgress()));
            if (fade > 0) graphics.fill(panelLeft(), PANEL_TOP, width, height, 20, fade << 24 | 0x101e27);
            graphics.flush();
            return tooltip;
        } finally {
            pose.popPose();
        }
    }

    private List<Component> keyTooltip(KeyboardLayout.Key key, List<ControlCatalog.Action> actions) {
        var tooltip = new ArrayList<Component>();
        tooltip.add(InputConstants.Type.KEYSYM.getOrCreate(key.code()).getDisplayName());
        if (actions.isEmpty()) tooltip.add(Component.translatable(TEXT + "unbound"));
        for (var action : actions) tooltip.add(Component.translatable(TEXT + "assignment", action.label(), ControlCatalog.keyText(action.binding())));
        return tooltip;
    }

    private List<Component> renderPanel(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = panelLeft();
        int panelWidth = panelWidth();
        graphics.fill(x, PANEL_TOP, x + panelWidth, height, 0xff101e27);
        graphics.fill(x, PANEL_TOP, x + 1, height, 0xff4b727d);
        var key = selectedBinding();
        graphics.drawString(font, ControlCatalog.keyText(key), x + MARGIN, 36, TEXT_COLOR);
        paintButton(graphics, x + panelWidth - 22, 31, 16, 17, Component.literal("×"), false,
                mouseX >= x + panelWidth - 22 && mouseX < x + panelWidth - 6 && mouseY >= 31 && mouseY < 48);
        graphics.drawString(font, Component.translatable(TEXT + "assigned", panelAssignments()), x + MARGIN, 53, MUTED);
        paintButton(graphics, x + panelWidth - 73, 48, 63, 16,
                Component.translatable(TEXT + "modifier." + panelModifier.name().toLowerCase(Locale.ROOT)), false,
                mouseX >= x + panelWidth - 73 && mouseX < x + panelWidth - 10 && mouseY >= 48 && mouseY < 64);
        graphics.fill(x + MARGIN, ROWS_TOP - 3, x + panelWidth - MARGIN, ROWS_TOP - 2, 0xff34535f);
        List<Component> tooltip = List.of();
        int bottom = height - 6;
        var actions = panelRows();
        graphics.enableScissor(x, ROWS_TOP, Math.min(width, x + panelWidth), bottom);
        for (int i = panelScroll / ROW; i < actions.size(); i++) {
            int y = ROWS_TOP + i * ROW - panelScroll;
            if (y >= bottom) break;
            var action = actions.get(i);
            boolean assigned = key.equals(action.binding());
            boolean inherited = action.effective().source() != ControlLayers.Source.PLAYER;
            boolean hover = panelOpen && mouseX >= x && mouseX < width && mouseY >= Math.max(y, ROWS_TOP) && mouseY < Math.min(y + ROW, bottom);
            if (hover || assigned) graphics.fill(x + 2, y, x + panelWidth - 2, y + ROW - 1, hover ? 0xff213945 : 0xff142c35);
            int box = x + MARGIN;
            graphics.renderOutline(box, y + 6, 9, 9, assigned ? ACCENT : 0xff536f7a);
            if (assigned) graphics.fill(box + 2, y + 8, box + 7, y + 13, inherited ? MUTED : ACCENT);
            graphics.drawString(font, font.plainSubstrByWidth(action.label().getString(), panelWidth - 34), box + 15, y + 6,
                    !action.conflicts().isEmpty() ? CONFLICT : TEXT_COLOR);
            if (hover) tooltip = actionTooltip(action);
        }
        graphics.disableScissor();
        if (actions.isEmpty()) graphics.drawString(font, Component.translatable(TEXT + "no_results"), x + MARGIN, ROWS_TOP + 4, MUTED);
        return tooltip;
    }

    static List<Component> actionTooltip(ControlCatalog.Action action) {
        var details = new ArrayList<Component>();
        details.add(action.label());
        details.add(Component.literal(action.mod()));
        details.add(Component.translatable(TEXT + "effective", ControlCatalog.keyText(action.binding()), source(action.effective())));
        details.add(Component.translatable(TEXT + "fallback", ControlCatalog.keyText(action.fallback().value()), source(action.fallback())));
        for (var conflict : action.conflicts()) details.add(Component.translatable(TEXT + "conflict_with", conflict));
        return details;
    }

    static Component source(ControlLayers.Resolved resolved) {
        return Component.translatable(TEXT + "source." + resolved.source().name().toLowerCase(Locale.ROOT));
    }

    private List<ControlCatalog.Action> panelRows() {
        // Rebuild on binding edits and search changes, then render only the visible rows.
        long revision = controls.revision();
        if (panelRevision != revision) {
            panelRevision = revision;
            var current = selectedBinding();
            panelActions = catalog.actions().stream().filter(action -> action.matches(panelQuery))
                    .sorted(Comparator.comparing(action -> !action.binding().equals(current))).toList();
        }
        return panelActions;
    }

    private int panelAssignments() {
        var key = selectedBinding();
        return (int) catalog.forKey(key.key()).stream().filter(action -> key.equals(action.binding())).count();
    }

    private BindingValue selectedBinding() {
        var code = InputConstants.Type.KEYSYM.getOrCreate(selected.code());
        return new BindingValue(code.getName(), KeyModifier.isKeyCodeModifier(code) ? BindingValue.Modifier.NONE : panelModifier);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (capture != null) {
            finishCapture(InputConstants.Type.MOUSE.getOrCreate(button), BindingValue.Modifier.valueOf(KeyModifier.getActiveModifier().name()));
            return true;
        }
        if (panelOpen) {
            int x = panelLeft();
            if (mouseX < x || mouseY < PANEL_TOP) {
                closePanel();
                return true;
            }
            if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return true;
            if (mouseX >= x + panelWidth() - 22 && mouseY >= 31 && mouseY < 48) {
                closePanel();
                return true;
            }
            if (!KeyModifier.isKeyCodeModifier(InputConstants.Type.KEYSYM.getOrCreate(selected.code()))
                    && mouseX >= x + panelWidth() - 73 && mouseY >= 48 && mouseY < 64) {
                var options = BindingValue.Modifier.values();
                panelModifier = options[(panelModifier.ordinal() + 1) % options.length];
                panelRevision = -1;
                panelScroll = 0;
                return true;
            }
            if (mouseY >= ROWS_TOP && mouseY < height - 6) {
                var actions = panelRows();
                int index = (int) (mouseY - ROWS_TOP + panelScroll) / ROW;
                if (index < actions.size()) {
                    var action = actions.get(index);
                    var key = selectedBinding();
                    if (key.equals(action.binding())) controls.clear(action.id());
                    else controls.assign(action.id(), key);
                }
                return true;
            }
            super.mouseClicked(mouseX, mouseY, button);
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return super.mouseClicked(mouseX, mouseY, button);
        int clickedTab = tabs.at(mouseX, mouseY);
        if (clickedTab >= 0) {
            selectTab(Tab.values()[clickedTab]);
            return true;
        }
        if (tab == Tab.BINDINGS) {
            if (bindings.click(mouseX, mouseY)) return true;
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (tab == Tab.MOUSE) return super.mouseClicked(mouseX, mouseY, button);
        if (numpadButton().contains(mouseX, mouseY)) {
            var modes = ControlsProfiles.Numpad.values();
            controls.setNumpad(modes[(controls.numpad().ordinal() + 1) % modes.length]);
            return true;
        }
        var area = keyboardArea();
        for (var key : KeyboardLayout.keys()) {
            if ((!key.keypad() || area.numpad()) && area.position(key).contains(mouseX, mouseY)) {
                openPanel(key);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (tab == Tab.MOUSE && mouse.isDragging()) {
            setDragging(false);
            return mouse.mouseReleased(x, y, button);
        }
        return super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (capture != null) return true;
        if (tab == Tab.BINDINGS) return bindings.scroll(delta);
        if (!panelOpen) return super.mouseScrolled(mouseX, mouseY, delta);
        int limit = Math.max(0, panelRows().size() * ROW - (height - 6 - ROWS_TOP));
        panelScroll = Math.max(0, Math.min(limit, panelScroll - (int) Math.round(delta * ROW * 2)));
        return true;
    }

    void startCapture(String id) {
        capture = id;
        heldModifier = null;
        setFocused(null);
        updateTabWidgets();
    }

    private void finishCapture(InputConstants.Key key, BindingValue.Modifier modifier) {
        String id = capture;
        capture = null;
        heldModifier = null;
        updateTabWidgets();
        if (key != null) controls.assign(id, new BindingValue(key.getName(), modifier));
    }

    @Override
    public boolean keyPressed(int code, int scanCode, int modifiers) {
        if (capture == null) return super.keyPressed(code, scanCode, modifiers);
        if (code == GLFW.GLFW_KEY_ESCAPE) return back();
        var key = InputConstants.getKey(code, scanCode);
        if (KeyModifier.isKeyCodeModifier(key)) heldModifier = key;
        else {
            var modifier = KeyModifier.getActiveModifier();
            if ((modifiers & GLFW.GLFW_MOD_SHIFT) != 0) modifier = KeyModifier.SHIFT;
            else if ((modifiers & GLFW.GLFW_MOD_CONTROL) != 0) modifier = KeyModifier.CONTROL;
            else if ((modifiers & GLFW.GLFW_MOD_ALT) != 0) modifier = KeyModifier.ALT;
            finishCapture(key, BindingValue.Modifier.valueOf(modifier.name()));
        }
        return true;
    }

    @Override
    public boolean keyReleased(int code, int scanCode, int modifiers) {
        if (capture == null) return super.keyReleased(code, scanCode, modifiers);
        if (heldModifier != null && heldModifier.equals(InputConstants.getKey(code, scanCode))) {
            finishCapture(heldModifier, BindingValue.Modifier.NONE);
        }
        return true;
    }

    private void openPanel(KeyboardLayout.Key key) {
        selected = key;
        panelModifier = BindingValue.Modifier.NONE;
        panelScroll = 0;
        panelRevision = -1;
        panelSearch.setValue("");
        panelFrom = panelProgress();
        panelChanged = Util.getMillis();
        panelOpen = true;
        setFocused(panelSearch);
        updatePanelInput();
    }

    private void closePanel() {
        panelFrom = panelProgress();
        panelChanged = Util.getMillis();
        panelOpen = false;
        setFocused(null);
        updatePanelInput();
    }

    private void updatePanelInput() {
        panelSearch.visible = panelOpen && tab == Tab.KEYBOARD;
        panelSearch.active = panelSearch.visible;
        panelSearch.setX(panelLeft() + MARGIN + 6);
    }

    private float panelProgress() {
        return panelFrom + ((panelOpen ? 1 : 0) - panelFrom) * SettingsTabs.ease(Util.getMillis() - panelChanged);
    }

    private int panelWidth() { return Math.min(304, Math.max(190, width * 43 / 100)); }
    private int panelLeft() { return width - Math.round(panelWidth() * panelProgress()); }

    private Rect numpadButton() { return new Rect(width - 111, height - 26, 101, 18); }

    private Component modeName() {
        return Component.translatable(TEXT + "numpad." + controls.numpad().name().toLowerCase(Locale.ROOT));
    }

    private KeyboardArea keyboardArea() {
        boolean numpad = switch (controls.numpad()) {
            case SHOW -> true;
            case HIDE -> false;
            case AUTO -> controls.sawKeypad() || KeyboardLayout.keys().stream().anyMatch(key -> key.keypad() && !catalog.forKey(key.name()).isEmpty());
        };
        float columns = numpad ? KeyboardLayout.WIDTH_WITH_NUMPAD : KeyboardLayout.WIDTH;
        float space = Math.min((width - 2f * MARGIN) / columns, (height - HEADER - 39f) / KeyboardLayout.HEIGHT);
        float pitch = Math.max(1, Math.min(33f, space));
        float x = (width - pitch * columns) / 2;
        float y = HEADER + (height - HEADER - 31f - pitch * KeyboardLayout.HEIGHT) / 2;
        return new KeyboardArea(numpad, x, y, pitch);
    }

    private record KeyboardArea(boolean numpad, float x, float y, float pitch) {
        Rect position(KeyboardLayout.Key key) {
            return new Rect(Math.round(x + key.x() * pitch), Math.round(y + key.y() * pitch),
                    Math.max(1, Math.round(key.width() * pitch) - 2), Math.max(1, Math.round(key.height() * pitch) - 2));
        }
    }

    static record Rect(int x, int y, int w, int h) {
        int right() { return x + w; }
        int bottom() { return y + h; }
        boolean contains(double mouseX, double mouseY) { return mouseX >= x && mouseX < right() && mouseY >= y && mouseY < bottom(); }
    }

    void paintButton(GuiGraphics graphics, int x, int y, int w, int h, Component message, boolean active, boolean hover) {
        SettingsTabs.button(graphics, font, x, y, w, h, message, active, hover);
    }
}
