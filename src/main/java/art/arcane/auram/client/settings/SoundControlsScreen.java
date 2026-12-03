package art.arcane.auram.client.settings;

import com.mojang.logging.LogUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class SoundControlsScreen extends Screen {
    private static final String TEXT = "gui.auram.sound.";
    private static final Logger LOGGER = LogUtils.getLogger();

    private final SettingsTabs tabs = new SettingsTabs(List.of(text("general"), text("specific")));
    private final SoundEditFlow edits = new SoundEditFlow(this::changed, this::apply, this::discard);
    private SettingsList general;
    private SettingsList specific;
    private GeneralSoundSettings generalSounds;
    private DynamicSoundSettings sounds;
    private boolean specificSelected;
    private String generalQuery = "";
    private String specificQuery = "";
    private boolean unavailable;
    private Button configure;
    private Button applyButton;
    private Button cancel;
    private List<Button> dialogButtons;
    private int dialogLeft;
    private int dialogTop;
    private int dialogWidth;
    private int dialogHeight;
    private final List<PreviewButton> previewButtons = new ArrayList<>();
    private Component feedback = Component.empty();

    public SoundControlsScreen() {
        super(Component.translatable("options.sounds.title"));
    }

    @Override
    protected void init() {
        if (general != null) {
            generalQuery = general.query();
            general = null;
        }
        if (specific != null) {
            specificQuery = specific.query();
            specific = null;
        }
        configure = addRenderableWidget(new SoundButton(6, height - 24, 116, 19,
                text("configure"), false, () -> requestTab(true)));
        applyButton = addRenderableWidget(new SoundButton(width - 78, height - 24, 72, 19,
                text("apply"), true, this::apply));
        initDialog();
        if (specificSelected) attachSpecific();
        else attachGeneral();
        updateWidgets();
        if (hasLeaveDialog()) setInitialFocus(cancel);
    }

    private void attachGeneral() {
        if (general != null) return;
        if (generalSounds == null) generalSounds = new GeneralSoundSettings(minecraft);
        general = addWidget(new SettingsList(minecraft, tabs, width, height - 29, generalSounds.rows(),
                Component.translatable("gui.auram.settings.search"), generalQuery));
    }

    private void attachSpecific() {
        if (specific != null) return;
        if (sounds == null && !unavailable) {
            try {
                sounds = new DynamicSoundSettings();
            } catch (ClassNotFoundException ex) {
                unavailable = true;
            } catch (ReflectiveOperationException | LinkageError ex) {
                unavailable = true;
                LOGGER.warn("Could not load Dynamic Surroundings sound controls", ex);
            }
        }
        previewButtons.clear();
        var rows = sounds == null ? List.<SettingsList.Row>of() : sounds.rules().stream().map(this::soundRow).toList();
        specific = addWidget(new SettingsList(minecraft, tabs, width, height - 29, rows, text("search"), specificQuery));
    }

    private SettingsList.Row soundRow(DynamicSoundSettings.Rule rule) {
        return new SettingsList.Row(Component.literal(rule.id.toString()), rule.searchText, () -> {
            var cull = toggle("cull", () -> rule.values().cull(), value -> sounds.edit(rule, rule.values().withCull(value)));
            var block = toggle("block", () -> rule.values().block(), value -> sounds.edit(rule, rule.values().withBlock(value)));
            var preview = new PreviewButton(rule);
            previewButtons.add(preview);
            var volume = new SoundVolumeSlider(rule.values().volume(), DynamicSoundSettings.MAX_VOLUME, true,
                    value -> sounds.edit(rule, rule.values().withVolume(value)));
            volume.setTooltip(Tooltip.create(text("volume.help")));
            return List.of(cull, block, preview, volume);
        }, rule::tooltip);
    }

    private Button toggle(String key, BooleanSupplier enabled, Consumer<Boolean> update) {
        var button = Button.builder(toggleText(key, enabled.getAsBoolean()), widget -> {
            boolean value = !enabled.getAsBoolean();
            update.accept(value);
            widget.setMessage(toggleText(key, value));
        }).bounds(0, 0, 39, 20).build();
        button.setTooltip(Tooltip.create(text(key + ".help")));
        return button;
    }

    private static Component toggleText(String key, boolean enabled) {
        Component label = text(key);
        return enabled ? label.copy().withStyle(style -> style.withColor(SettingsTabs.ACCENT & 0xffffff).withUnderlined(true)) : label;
    }

    private void requestTab(boolean next) {
        if (specificSelected != next) leave(() -> select(next));
    }

    private void select(boolean next) {
        stopPreview();
        setFocused(null);
        feedback = Component.empty();
        specificSelected = next;
        if (next) attachSpecific();
        else attachGeneral();
        tabs.select(next ? 1 : 0);
        updateWidgets();
    }

    private void updateWidgets() {
        boolean prompting = hasLeaveDialog();
        if (general != null) general.active(!specificSelected && !prompting);
        if (specific != null) specific.active(specificSelected && !prompting);
        configure.visible = configure.active = !specificSelected && !prompting;
        dialogButtons.forEach(button -> button.visible = button.active = prompting);
        updateApplyButton();
    }

    private void updateApplyButton() {
        applyButton.visible = applyButton.active = !hasLeaveDialog() && changed();
        if (!applyButton.visible && getFocused() == applyButton) setFocused(null);
    }

    private boolean changed() {
        return specificSelected ? sounds != null && sounds.changed() : generalSounds != null && generalSounds.changed();
    }

    private boolean apply() {
        if (!changed()) return true;
        try {
            if (specificSelected) sounds.save();
            else generalSounds.apply();
            feedback = Component.empty();
            updateApplyButton();
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            LOGGER.warn("Could not apply sound settings", ex);
            feedback = text("save_failed");
            return false;
        }
    }

    private void discard() {
        if (specificSelected) {
            stopPreview();
            sounds.discard();
            specificQuery = specific.query();
            removeWidget(specific);
            specific = null;
            previewButtons.clear();
        } else {
            generalQuery = general.query();
            removeWidget(general);
            general = null;
            generalSounds = null;
        }
        feedback = Component.empty();
    }

    public boolean hasLeaveDialog() { return edits.prompting(); }

    public void leave(Runnable next) {
        if (hasLeaveDialog()) return;
        edits.leave(next);
        if (hasLeaveDialog()) {
            setDragging(false);
            setFocused(null);
            updateWidgets();
            setInitialFocus(cancel);
        }
    }

    public boolean cancelLeave() {
        if (!hasLeaveDialog()) return false;
        resolve(SoundEditFlow.Choice.CANCEL);
        return true;
    }

    private void resolve(SoundEditFlow.Choice choice) {
        edits.resolve(choice);
        if (!hasLeaveDialog()) {
            setFocused(null);
            if (current() != null) updateWidgets();
        }
    }

    @Override
    public void removed() {
        stopPreview();
    }

    @Override
    public void tick() {
        var list = current();
        if (list != null) list.tick();
        if (sounds == null || sounds.previewed() == null) return;
        try {
            var playing = sounds.previewed();
            sounds.tick();
            if (playing != sounds.previewed()) updatePreviewButtons();
        } catch (ReflectiveOperationException | LinkageError ex) {
            LOGGER.warn("Could not track sound preview", ex);
            stopPreview();
        }
    }

    private void stopPreview() {
        if (sounds == null || sounds.previewed() == null) return;
        try {
            sounds.stopPreview();
            updatePreviewButtons();
        } catch (ReflectiveOperationException | LinkageError ex) {
            LOGGER.warn("Could not stop sound preview", ex);
        }
    }

    private void updatePreviewButtons() {
        for (var button : previewButtons) button.sync();
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (hasLeaveDialog()) {
            super.mouseClicked(x, y, button);
            if (!hasLeaveDialog()) setFocused(null);
            return true;
        }
        int tab = tabs.at(x, y);
        if (tab >= 0 && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            requestTab(tab == 1);
            return true;
        }
        boolean handled = super.mouseClicked(x, y, button);
        if (hasLeaveDialog()) setInitialFocus(cancel);
        return handled;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        var list = current();
        if (list != null && list.isDragging()) {
            setDragging(false);
            return list.mouseReleased(x, y, button);
        }
        return super.mouseReleased(x, y, button);
    }

    private SettingsList current() { return specificSelected ? specific : general; }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean prompting = hasLeaveDialog();
        int hoverX = prompting ? -1 : mouseX;
        int hoverY = prompting ? -1 : mouseY;
        tabs.render(graphics, font, width, hoverX, hoverY);
        var tooltip = current().render(graphics, hoverX, hoverY, partialTick);
        if (specificSelected && unavailable) {
            graphics.fill(0, SettingsTabs.HEIGHT + 3, width, height - 28, 0xff101c25);
            graphics.drawString(font, text("unavailable"), 14, SettingsTabs.HEIGHT + 11, SettingsTabs.MUTED);
        }
        graphics.fill(0, height - 29, width, height, 0xff13242d);
        graphics.fill(0, height - 29, width, height - 28, 0xff37505a);
        updateApplyButton();
        if (!prompting && changed()) {
            boolean failed = !feedback.getString().isEmpty();
            var status = failed ? feedback : text("pending");
            graphics.drawString(font, status, width - 86 - font.width(status), height - 18,
                    failed ? 0xffffad66 : SettingsTabs.MUTED);
        }
        super.render(graphics, hoverX, hoverY, partialTick);
        tabs.fade(graphics, width, height);
        if (prompting) renderDialog(graphics, mouseX, mouseY, partialTick);
        if (!tooltip.isEmpty()) graphics.renderTooltip(font, tooltip, mouseX, mouseY);
    }

    private void initDialog() {
        dialogWidth = Math.min(344, width - 24);
        int lines = font.split(text("leave.message"), dialogWidth - 32).size();
        dialogHeight = 83 + font.lineHeight * lines;
        dialogLeft = (width - dialogWidth) / 2;
        dialogTop = (height - dialogHeight) / 2;
        int y = dialogTop + dialogHeight - 33;
        int buttonWidth = (dialogWidth - 44) / 3;
        int left = dialogLeft + 16;
        cancel = dialogButton(left, y, buttonWidth, Component.translatable("gui.cancel"), SoundEditFlow.Choice.CANCEL);
        var discard = dialogButton(left + buttonWidth + 6, y, buttonWidth, text("leave.discard"), SoundEditFlow.Choice.DISCARD);
        var save = dialogButton(left + 2 * (buttonWidth + 6), y, buttonWidth, text("leave.apply"), SoundEditFlow.Choice.APPLY);
        dialogButtons = List.of(cancel, discard, save);
    }

    private Button dialogButton(int x, int y, int width, Component label, SoundEditFlow.Choice choice) {
        return addWidget(new SoundButton(x, y, width, 21, label, choice == SoundEditFlow.Choice.APPLY,
                () -> resolve(choice)));
    }

    private void renderDialog(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 210);
        int left = dialogLeft;
        int top = dialogTop;
        int right = left + dialogWidth;
        int bottom = top + dialogHeight;
        graphics.fill(0, 0, width, height, 0xb0081018);
        graphics.fill(left + 3, top + 4, right + 3, bottom + 4, 0xa000080d);
        graphics.fillGradient(left, top, right, bottom, 0xff1c3440, 0xff111f2a);
        graphics.renderOutline(left, top, dialogWidth, dialogHeight, 0xff557781);
        graphics.fill(left + 1, top + 1, right - 1, top + 3, SettingsTabs.ACCENT);
        graphics.drawString(font, text("leave.title"), left + 16, top + 15, SettingsTabs.TEXT);
        int y = top + 31;
        for (var line : font.split(text("leave.message"), dialogWidth - 32)) {
            graphics.drawString(font, line, left + 16, y, SettingsTabs.MUTED);
            y += font.lineHeight;
        }
        graphics.drawString(font, feedback, left + 16, y + 3, 0xffffad66);
        graphics.fill(left + 16, bottom - 40, right - 16, bottom - 39, 0xff3b5561);
        for (var button : dialogButtons) button.render(graphics, mouseX, mouseY, partialTick);
        graphics.pose().popPose();
    }

    private final class SoundButton extends Button {
        private final boolean primary;

        SoundButton(int x, int y, int width, int height, Component label, boolean primary, Runnable action) {
            super(x, y, width, height, label, ignored -> action.run(), DEFAULT_NARRATION);
            this.primary = primary;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int x = getX();
            int y = getY();
            if (!primary) graphics.fill(x, y, x + getWidth(), y + getHeight(), 0xff1b313d);
            SettingsTabs.button(graphics, font, x, y, getWidth(), getHeight(), getMessage(), primary, isHoveredOrFocused());
            if (isFocused()) graphics.renderOutline(x, y, getWidth(), getHeight(), SettingsTabs.ACCENT);
        }
    }

    private static Component text(String key) { return Component.translatable(TEXT + key); }

    private final class PreviewButton extends Button {
        private final DynamicSoundSettings.Rule rule;

        PreviewButton(DynamicSoundSettings.Rule rule) {
            super(0, 0, 23, 20, Component.literal("▶"), ignored -> play(rule), DEFAULT_NARRATION);
            this.rule = rule;
            active = rule.registered;
            sync();
        }

        void sync() {
            boolean playing = sounds != null && sounds.previewed() == rule;
            setMessage(Component.literal(playing ? "■" : "▶"));
            setTooltip(Tooltip.create(text(playing ? "stop" : "preview")));
        }
    }

    private void play(DynamicSoundSettings.Rule rule) {
        try {
            sounds.preview(rule);
            updatePreviewButtons();
        } catch (ReflectiveOperationException | LinkageError ex) {
            LOGGER.warn("Could not preview sound {}", rule.id, ex);
        }
    }

}
