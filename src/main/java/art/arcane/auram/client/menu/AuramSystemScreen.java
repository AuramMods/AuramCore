package art.arcane.auram.client.menu;

import art.arcane.auram.Auram;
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
import net.minecraft.client.gui.screens.SoundOptionsScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.VideoSettingsScreen;
import net.minecraft.client.gui.screens.controls.ControlsScreen;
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
    private int capturedButton = -1;
    private int margin;
    private int top;
    private int bottom;
    private int railWidth;

    AuramSystemScreen(PauseScreen originalPause) {
        super(Component.translatable("gui.auram.menu.system"));
        this.originalPause = originalPause;
    }

    @Override
    protected void init() {
        margin = Math.min(18, Math.max(6, width / 42));
        top = AuramMenu.BAR_HEIGHT + 10;
        bottom = Math.max(top + 1, height - 30);
        railWidth = Math.min(156, Math.max(76, width / 5));
        int detailX = margin + railWidth + 10;
        viewport = SettingsViewport.fit(detailX, top, Math.max(1, width - margin - detailX),
                bottom - top, section.minWidth, section.minHeight);

        int rowHeight = Math.max(10, Math.min(30, (bottom - top - 16) / Section.values().length));
        int y = top + 8;
        for (var item : Section.values()) {
            addRenderableWidget(new MenuButton(margin + 5, y, railWidth - 10, rowHeight, item.title,
                    ignored -> select(item), item));
            y += rowHeight;
        }

        if (section == Section.AURAM) {
            int quitWidth = Math.min(162, Math.max(40, viewport.width() - 20));
            addRenderableWidget(new MenuButton(detailX + (viewport.width() - quitWidth) / 2,
                    top + Math.max(2, (viewport.height() - 24) / 2), quitWidth, 24,
                    Component.translatable(LANGUAGE + "quit"), ignored -> confirmQuit(), null));
        }

        var advanced = new MenuButton(width - margin - 18, height - 24, 18, 18, ADVANCED,
                ignored -> {
                    if (mayLeavePane()) AuramMenu.openAdvancedPause(originalPause);
                }, null);
        advanced.setTooltip(Tooltip.create(ADVANCED));
        addRenderableWidget(advanced);
        attachPane();
    }

    private void select(Section next) {
        if (section == next || !mayLeavePane()) return;
        detachPane();
        pane = null;
        section = next;
        paneFocused = next.hasPane();
        rebuildWidgets();
    }

    boolean dismissPane() {
        if (pane == null) return false;
        if (mayLeavePane()) select(Section.AURAM);
        return true;
    }

    boolean paneUnderMouse(double x, double y) {
        return paneAttached && viewport.contains(x, y);
    }

    boolean editingText() {
        if (!paneAttached || !paneFocused) return false;
        var focus = pane.getFocused();
        while (focus instanceof ContainerEventHandler container) focus = container.getFocused();
        return focus instanceof EditBox || focus != null && focus.getClass().getName()
                .equals("org.embeddedt.embeddium.gui.frame.components.SearchTextFieldComponent");
    }

    boolean mayLeavePane() {
        return pane == null || section != Section.GRAPHICS || pane.shouldCloseOnEsc();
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
                case SOUND -> new SoundOptionsScreen(this, minecraft.options);
                case GRAPHICS -> createGraphicsPane();
                case INPUT -> new ControlsScreen(this, minecraft.options);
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
        detachPane();
    }

    @Override
    public void onClose() {
        if (!dismissPane() && !OriginClient.resumePicker(minecraft)) super.onClose();
    }

    @Override
    public void tick() {
        if (paneAttached) pane.tick();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.fillGradient(margin, top, margin + railWidth, bottom, 0xe9162630, 0xeb0c151e);
        graphics.renderOutline(margin, top, railWidth, bottom - top, 0xaa44616e);
        graphics.fillGradient(viewport.x(), top, width - margin, bottom, 0xab172630, 0xc60b141e);
        graphics.renderOutline(viewport.x(), top, viewport.width(), viewport.height(), 0x8d3c5462);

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
            graphics.drawCenteredString(font, GRAPHICS_PENDING, viewport.x() + viewport.width() / 2,
                    bottom + 10, 0xffebbf7c);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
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
            onClose();
            return true;
        }
        return paneAttached && paneFocused && pane.keyPressed(key, scan, modifiers)
                || super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean keyReleased(int key, int scan, int modifiers) {
        return paneAttached && paneFocused && pane.keyReleased(key, scan, modifiers)
                || super.keyReleased(key, scan, modifiers);
    }

    @Override
    public boolean charTyped(char character, int modifiers) {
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
        SOUND("sound", 334, 158),
        GRAPHICS("graphics", 552, 238),
        INPUT("input", 326, 172);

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
            } else if (item == null) {
                graphics.fill(x, y, x + width, y + height, gear ? 0xad14242f : 0xaa502d35);
            }
            if (selected) graphics.fill(x, y + 3, x + 2, y + height - 3, 0xff8ce6dc);
            if (item == null || isFocused()) {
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
                var label = font.substrByWidth(getMessage(), width - 20);
                graphics.drawString(font, Language.getInstance().getVisualOrder(label),
                        x + 11, y + (height - 8) / 2, color);
            }
        }
    }
}
