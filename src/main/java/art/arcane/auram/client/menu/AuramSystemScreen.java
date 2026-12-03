package art.arcane.auram.client.menu;

import art.arcane.auram.Auram;
import art.arcane.auram.client.controls.InputControlsScreen;
import art.arcane.auram.client.settings.SoundControlsScreen;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.VideoSettingsScreen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

final class AuramSystemScreen extends Screen {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String LANGUAGE = "gui.auram.menu.system.";
    private static final String EMBEDDIUM_ENTRY = "me.jellysquid.mods.sodium.client.gui.SodiumOptionsGUI";
    private static final String EMBEDDIUM_OPTIONS = "org.embeddedt.embeddium.gui.EmbeddiumVideoOptionsScreen";
    private static final int LABEL_INSET = 7;
    private static final int MAX_ROW_HEIGHT = 20;
    private static final int FOOTER_HEIGHT = 24;
    private static final ResourceLocation GEAR = new ResourceLocation(Auram.MODID, "textures/gui/menu_gear.png");
    private static final Component ADVANCED = Component.translatable(LANGUAGE + "advanced");
    private static final Component WORK_IN_PROGRESS = Component.translatable(LANGUAGE + "gameplay_wait");
    private static final Component GRAPHICS_PENDING = Component.translatable(LANGUAGE + "graphics_pending");

    private final PauseScreen originalPause;
    private Section section = Section.AURAM;
    private SettingsViewport viewport;
    private @Nullable Screen pane;
    private @Nullable Screen graphicsReplacement;
    private boolean initializingGraphicsEntry;
    private boolean paneAttached;
    private boolean paneFocused;
    private boolean escapeHandledUntilRelease;
    private int capturedButton = -1;
    private int railRowsEnd;

    AuramSystemScreen(PauseScreen originalPause) {
        super(Component.translatable("gui.auram.menu.system"));
        this.originalPause = originalPause;
    }

    @Override
    protected void init() {
        var sections = Section.values();
        int railWidth = 1;
        for (var item : sections) railWidth = Math.max(railWidth, font.width(item.title) + LABEL_INSET * 2);
        railWidth = Math.min(railWidth, Math.max(1, width / 4));
        int top = AuramMenu.BAR_HEIGHT;
        viewport = SettingsViewport.fit(railWidth, top, Math.max(1, width - railWidth),
                Math.max(1, height - top), section.minWidth, section.minHeight);

        int rowHeight = Math.max(1, Math.min(MAX_ROW_HEIGHT, (viewport.height() - FOOTER_HEIGHT) / sections.length));
        railRowsEnd = top;
        for (var item : sections) {
            var row = new MenuButton(0, railRowsEnd, railWidth, rowHeight, item.title, ignored -> select(item), item);
            if (font.width(item.title) > railWidth - LABEL_INSET * 2) row.setTooltip(Tooltip.create(item.title));
            addRenderableWidget(row);
            railRowsEnd += rowHeight;
        }

        if (section == Section.AURAM) {
            int quitWidth = Math.min(162, Math.max(40, viewport.width() - 20));
            addRenderableWidget(new MenuButton(railWidth + (viewport.width() - quitWidth) / 2,
                    top + Math.max(2, (viewport.height() - 24) / 2), quitWidth, 24,
                    Component.translatable(LANGUAGE + "quit"), ignored -> confirmQuit(), null));
        }

        var advanced = new MenuButton(LABEL_INSET - 3, height - 21, 18, 18, ADVANCED,
                ignored -> leavePane(() -> AuramMenu.openAdvancedPause(originalPause)), null);
        advanced.setTooltip(Tooltip.create(ADVANCED));
        addRenderableWidget(advanced);
        attachPane();
    }

    private void select(Section next) {
        if (section == next) return;
        leavePane(() -> {
            detachPane();
            pane = null;
            section = next;
            paneFocused = next.hasPane();
            rebuildWidgets();
        });
    }

    boolean dismissSection() {
        if (section == Section.AURAM) return false;
        select(Section.AURAM);
        return true;
    }

    void escapePressed() {
        if (!escapeHandledUntilRelease) onClose();
    }

    boolean hasInputOverlay() {
        return paneAttached && pane instanceof InputControlsScreen input && input.hasOverlay();
    }

    boolean hasKeyboardSettings() {
        return paneAttached && (pane instanceof InputControlsScreen || pane instanceof SoundControlsScreen);
    }

    boolean captureInputKey(int key, int scan, int action, int modifiers) {
        if (!(paneAttached && pane instanceof InputControlsScreen input && input.captureInProgress())) return false;
        if (action == GLFW.GLFW_PRESS) {
            if (key == GLFW.GLFW_KEY_ESCAPE) escapePressed();
            else input.keyPressed(key, scan, modifiers);
        }
        else if (action == GLFW.GLFW_RELEASE) input.keyReleased(key, scan, modifiers);
        return true;
    }

    boolean backInput() {
        return paneAttached && pane instanceof InputControlsScreen input && input.back();
    }

    boolean paneUnderMouse(double x, double y) {
        return paneAttached && viewport.contains(x, y);
    }

    boolean editingText() {
        if (paneAttached && pane instanceof InputControlsScreen input) {
            return input.editingText() || input.captureInProgress();
        }
        if (!paneAttached || !paneFocused) return false;
        var focus = pane.getFocused();
        while (focus instanceof ContainerEventHandler container) focus = container.getFocused();
        return focus instanceof EditBox || focus != null && focus.getClass().getName()
                .equals("org.embeddedt.embeddium.gui.frame.components.SearchTextFieldComponent");
    }

    boolean mayLeavePane() {
        return pane == null || section != Section.GRAPHICS || pane.shouldCloseOnEsc();
    }

    boolean hasSoundDialog() {
        return pane instanceof SoundControlsScreen sound && sound.hasLeaveDialog();
    }

    void leavePane(Runnable next) {
        if (!mayLeavePane()) return;
        if (pane instanceof SoundControlsScreen sound) sound.leave(next);
        else next.run();
    }

    boolean ownsPane(Screen screen) {
        return pane != null && pane == screen;
    }

    boolean captureGraphicsReplacement(Screen candidate) {
        if (!initializingGraphicsEntry || !candidate.getClass().getName().equals(EMBEDDIUM_OPTIONS)) return false;
        graphicsReplacement = candidate;
        return true;
    }

    private void attachPane() {
        if (!section.hasPane()) return;
        if (pane == null) {
            pane = switch (section) {
                case SOUND -> new SoundControlsScreen();
                case GRAPHICS -> createGraphicsPane();
                case INPUT -> new InputControlsScreen();
                default -> throw new IllegalStateException(section.name());
            };
        }
        if (!paneAttached) {
            pane.added();
            paneAttached = true;
        }
        var child = pane;
        initializingGraphicsEntry = child.getClass().getName().equals(EMBEDDIUM_ENTRY);
        try {
            child.init(minecraft, viewport.nativeWidth(), viewport.nativeHeight());
        } finally {
            initializingGraphicsEntry = false;
        }
        if (graphicsReplacement != null) {
            detachPane();
            pane = graphicsReplacement;
            graphicsReplacement = null;
            attachPane();
        }
    }

    private Screen createGraphicsPane() {
        if (ModList.get().isLoaded("embeddium")) {
            try {
                // Let the native entry construct its pages, including additions from other mods.
                return (Screen) Class.forName(EMBEDDIUM_ENTRY).getConstructor(Screen.class).newInstance(this);
            } catch (ReflectiveOperationException | LinkageError ex) {
                LOGGER.warn("Could not open Embeddium video settings from the System pane", ex);
            }
        }
        return new VideoSettingsScreen(this, minecraft.options);
    }

    private void detachPane() {
        capturedButton = -1;
        if (!paneAttached) return;
        paneAttached = false;
        pane.removed();
    }

    @Override
    public void removed() {
        escapeHandledUntilRelease = false;
        detachPane();
    }

    @Override
    public void onClose() {
        if (pane instanceof SoundControlsScreen sound && sound.cancelLeave() || backInput()) {
            escapeHandledUntilRelease = true;
        } else if (dismissSection()) {
            escapeHandledUntilRelease = section == Section.AURAM || hasSoundDialog();
        } else if (!OriginClient.resumePicker(minecraft)) {
            super.onClose();
        }
    }

    @Override
    public void tick() {
        if (paneAttached) pane.tick();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int top = viewport.y();
        int railWidth = viewport.x();
        graphics.fill(0, top, railWidth, height, 0xe313202a);
        graphics.fill(railWidth, top, width, height, 0x9c0c151c);
        graphics.fill(railWidth - 1, top, railWidth, height, 0xaa354956);

        if (paneAttached) {
            var child = pane;
            boolean hover = viewport.contains(mouseX, mouseY);
            int localX = hover ? (int) viewport.localX(mouseX) : -1;
            int localY = hover ? (int) viewport.localY(mouseY) : -1;
            SettingsViewport.render(graphics, viewport,
                    () -> child.renderWithTooltip(graphics, localX, localY, partialTick));
        } else if (section == Section.GAMEPLAY) {
            graphics.drawCenteredString(font, WORK_IN_PROGRESS, viewport.x() + viewport.width() / 2,
                    top + viewport.height() / 2 - 4, 0xffb5c7ce);
        }
        if (!mayLeavePane()) {
            int y = railRowsEnd + 6;
            for (var line : font.split(GRAPHICS_PENDING, Math.max(1, railWidth - LABEL_INSET * 2))) {
                if (y + font.lineHeight > height - FOOTER_HEIGHT) break;
                graphics.drawString(font, line, LABEL_INSET, y, 0xffebbf7c);
                y += font.lineHeight;
            }
        }
        if (hasSoundDialog()) {
            super.render(graphics, -1, -1, partialTick);
            graphics.fill(0, top, railWidth, height, 0xb0081018);
        } else {
            super.render(graphics, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (hasSoundDialog() && !paneUnderMouse(mouseX, mouseY)) return true;
        if (hasInputOverlay() && !paneUnderMouse(mouseX, mouseY)) return backInput();
        if (paneUnderMouse(mouseX, mouseY)) {
            setFocused(null);
            paneFocused = true;
            var child = pane;
            boolean handled = child.mouseClicked(viewport.localX(mouseX), viewport.localY(mouseY), button);
            if (handled && paneAttached && pane == child) capturedButton = button;
            return true;
        }
        paneFocused = false;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (paneAttached && capturedButton == button) {
            capturedButton = -1;
            return pane.mouseReleased(viewport.localX(mouseX), viewport.localY(mouseY), button);
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (paneAttached && capturedButton == button) {
            return pane.mouseDragged(viewport.localX(mouseX), viewport.localY(mouseY), button,
                    deltaX / viewport.scale(), deltaY / viewport.scale());
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (paneUnderMouse(mouseX, mouseY)) {
            return pane.mouseScrolled(viewport.localX(mouseX), viewport.localY(mouseY), delta);
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            escapePressed();
            return true;
        }
        if (hasSoundDialog()) {
            pane.keyPressed(key, scan, modifiers);
            return true;
        }
        return paneAttached && paneFocused && pane.keyPressed(key, scan, modifiers)
                || super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean keyReleased(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE) escapeHandledUntilRelease = false;
        return paneAttached && paneFocused && pane.keyReleased(key, scan, modifiers)
                || super.keyReleased(key, scan, modifiers);
    }

    @Override
    public boolean charTyped(char character, int modifiers) {
        if (hasSoundDialog()) return true;
        return paneAttached && paneFocused && pane.charTyped(character, modifiers)
                || super.charTyped(character, modifiers);
    }

    private void confirmQuit() {
        minecraft.getReportingContext().draftReportHandled(minecraft, this, this::quitToTitle, true);
    }

    private void quitToTitle() {
        boolean local = minecraft.isLocalServer();
        minecraft.level.disconnect();
        if (local) {
            minecraft.clearLevel(new GenericDirtMessageScreen(Component.translatable("menu.savingLevel")));
        } else {
            minecraft.clearLevel();
        }
        minecraft.setScreen(new TitleScreen());
    }

    private enum Section {
        AURAM("auram", 1, 1),
        GAMEPLAY("gameplay", 1, 1),
        SOUND("sound", 376, 170),
        GRAPHICS("graphics", 552, 238),
        INPUT("input", 432, 218);

        private final Component title;
        private final int minWidth;
        private final int minHeight;

        Section(String title, int minWidth, int minHeight) {
            this.title = Component.translatable(LANGUAGE + title);
            this.minWidth = minWidth;
            this.minHeight = minHeight;
        }

        boolean hasPane() {
            return this == SOUND || this == GRAPHICS || this == INPUT;
        }
    }

    private final class MenuButton extends Button {
        private final @Nullable Section item;

        private MenuButton(int x, int y, int width, int height, Component title, OnPress press, @Nullable Section item) {
            super(x, y, width, height, title, press, DEFAULT_NARRATION);
            this.item = item;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int x = getX();
            int y = getY();
            boolean selected = item != null && item == section;
            boolean highlighted = isHoveredOrFocused();
            boolean gear = getMessage() == ADVANCED;
            if (selected || highlighted) {
                graphics.fillGradient(x, y + 1, x + width, y + height - 1,
                        selected ? 0xbd285060 : 0x85304d59, selected ? 0x973a656b : 0x48294051);
            } else if (item == null && !gear) {
                graphics.fill(x, y, x + width, y + height, 0xaa502d35);
            }
            if (selected) graphics.fill(x, y + 3, x + 2, y + height - 3, 0xff8ce6dc);
            if (item == null && !gear || isFocused()) {
                graphics.renderOutline(x, y, width, height, highlighted ? 0xff8fc8cf : 0x99597481);
            }
            int color = selected || highlighted ? 0xffeffffd : 0xffbfd0d9;
            if (gear) {
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                graphics.blit(GEAR, x + 3, y + 3, 12, 12, 0, 0, 16, 16, 16, 16);
                RenderSystem.disableBlend();
            } else if (item == null) {
                graphics.drawCenteredString(font, getMessage(), x + width / 2, y + (height - 8) / 2, color);
            } else {
                var label = font.substrByWidth(getMessage(), Math.max(0, width - LABEL_INSET * 2));
                graphics.drawString(font, Language.getInstance().getVisualOrder(label),
                        x + LABEL_INSET, y + (height - 8) / 2, color);
            }
        }
    }
}
