package art.arcane.auram.client.settings;

import com.mojang.logging.LogUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;

public final class SoundControlsScreen extends Screen {
    private static final String TEXT = "gui.auram.sound.";
    private static final Logger LOGGER = LogUtils.getLogger();

    private final SettingsTabs tabs = new SettingsTabs(List.of(text("general"), text("specific")));
    private final Runnable done;
    private SettingsList general;
    private SettingsList specific;
    private DynamicSoundSettings sounds;
    private boolean specificSelected;
    private String specificQuery = "";
    private boolean unavailable;
    private Button configure;
    private Button save;
    private Button cancel;
    private Button doneButton;
    private final List<PreviewButton> previewButtons = new ArrayList<>();
    private Component feedback = Component.empty();

    public SoundControlsScreen(Runnable done) {
        super(Component.translatable("options.sounds.title"));
        this.done = done;
    }

    @Override
    protected void init() {
        var options = minecraft.options;
        var rows = new ArrayList<SettingsList.Row>();
        for (SoundSource source : SoundSource.values()) rows.add(SettingsList.nativeOption(minecraft, options.getSoundSourceOptionInstance(source)));
        rows.add(SettingsList.nativeOption(minecraft, options.soundDevice()));
        rows.add(SettingsList.nativeOption(minecraft, options.showSubtitles()));
        rows.add(SettingsList.nativeOption(minecraft, options.directionalAudio()));
        general = addWidget(new SettingsList(minecraft, tabs, width, height - 29, rows,
                Component.translatable("gui.auram.settings.search"), general == null ? "" : general.query()));
        configure = addRenderableWidget(footer(6, 116, text("configure"), () -> select(true)));
        doneButton = addRenderableWidget(footer(width - 78, 72, Component.translatable("gui.done"), done));
        save = addRenderableWidget(footer(width - 154, 72, Component.translatable("gui.done"), this::saveSpecific));
        cancel = addRenderableWidget(footer(width - 78, 72, Component.translatable("gui.cancel"), () -> {
            stopPreview();
            sounds = null;
            if (specific != null) {
                specificQuery = specific.query();
                removeWidget(specific);
                specific = null;
            }
            previewButtons.clear();
            select(false);
        }));
        if (specific != null) {
            specificQuery = specific.query();
            specific = null;
        }
        if (specificSelected) attachSpecific();
        updateWidgets();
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
            var cull = toggle("cull", () -> rule.cull, value -> rule.cull = value);
            var block = toggle("block", () -> rule.block, value -> rule.block = value);
            var preview = new PreviewButton(rule);
            previewButtons.add(preview);
            return List.of(cull, block, preview, new Volume(rule));
        }, rule::tooltip);
    }

    private Button toggle(String key, java.util.function.BooleanSupplier enabled, java.util.function.Consumer<Boolean> update) {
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

    private Button footer(int x, int width, Component label, Runnable action) {
        return new FooterButton(x, width, label, action);
    }

    private final class FooterButton extends Button {
        FooterButton(int x, int width, Component label, Runnable action) {
            super(x, SoundControlsScreen.this.height - 24, width, 19, label, ignored -> action.run(), DEFAULT_NARRATION);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            SettingsTabs.button(graphics, font, getX(), getY(), getWidth(), getHeight(), getMessage(),
                    isFocused(), isHovered());
        }
    }

    private void select(boolean next) {
        if (specificSelected == next) return;
        stopPreview();
        setFocused(null);
        feedback = Component.empty();
        specificSelected = next;
        if (next) attachSpecific();
        tabs.select(next ? 1 : 0);
        updateWidgets();
    }

    private void updateWidgets() {
        general.active(!specificSelected);
        if (specific != null) specific.active(specificSelected);
        configure.visible = doneButton.visible = !specificSelected;
        save.visible = cancel.visible = specificSelected;
        save.active = sounds != null;
    }

    private void saveSpecific() {
        try {
            sounds.save();
            select(false);
        } catch (ReflectiveOperationException | LinkageError ex) {
            LOGGER.warn("Could not save pack sound controls", ex);
            feedback = text("save_failed");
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
        int tab = tabs.at(x, y);
        if (tab >= 0 && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            select(tab == 1);
            return true;
        }
        return super.mouseClicked(x, y, button);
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
        tabs.render(graphics, font, width, mouseX, mouseY);
        var tooltip = current().render(graphics, mouseX, mouseY, partialTick);
        if (specificSelected && unavailable) {
            graphics.fill(0, SettingsTabs.HEIGHT + 3, width, height - 28, 0xff101c25);
            graphics.drawString(font, text("unavailable"), 14, SettingsTabs.HEIGHT + 11, SettingsTabs.MUTED);
        }
        graphics.fill(0, height - 29, width, height, 0xff13242d);
        graphics.fill(0, height - 29, width, height - 28, 0xff37505a);
        graphics.drawString(font, feedback, 8, height - 18, 0xffffad66);
        super.render(graphics, mouseX, mouseY, partialTick);
        tabs.fade(graphics, width, height);
        if (!tooltip.isEmpty()) graphics.renderTooltip(font, tooltip, mouseX, mouseY);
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

    private static final class Volume extends AbstractSliderButton {
        private final DynamicSoundSettings.Rule rule;

        Volume(DynamicSoundSettings.Rule rule) {
            super(0, 0, 50, 20, Component.empty(),
                    Math.max(0, Math.min(1, rule.volume / (double) DynamicSoundSettings.MAX_VOLUME)));
            this.rule = rule;
            setTooltip(Tooltip.create(text("volume.help")));
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(rule.volume == 0 ? Component.translatable("options.off") : Component.literal(rule.volume + "%"));
        }

        @Override
        protected void applyValue() {
            rule.volume = (int) Math.round(value * DynamicSoundSettings.MAX_VOLUME);
        }
    }
}
