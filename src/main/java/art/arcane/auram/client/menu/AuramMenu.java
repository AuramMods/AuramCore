package art.arcane.auram.client.menu;

import art.arcane.auram.Auram;
import art.arcane.auram.origin.ZeroDimension;
import art.arcane.auram.books.BookNetwork;
import art.arcane.auram.books.BookLibraryNetwork;
import art.arcane.auram.client.adapt.AdaptBookViewport;
import art.arcane.auram.mixin.menu.PauseScreenAccess;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class AuramMenu {
    public static final int BAR_HEIGHT = 30;
    private static final int ICON_SIZE = 16;
    private static final int ICON_TAB_WIDTH = 36;
    private static final int MIN_ICON_TAB_WIDTH = 24;
    private static final int LABEL_ICON_GAP = 4;
    private static final int LABEL_PADDING = 7;
    private static final FormattedText ELLIPSIS = FormattedText.of("…");
    private static final int TAB_GAP = 4;
    private static final String BOOKS_BINDING = "key.auram.books";
    private static final KeyMapping BOOKS_KEY = new KeyMapping(BOOKS_BINDING, GLFW.GLFW_KEY_B, "key.categories.auram");
    private static final String SOCIAL_BINDING = "key.auram.social";
    private static final KeyMapping SOCIAL_KEY = new KeyMapping(SOCIAL_BINDING, GLFW.GLFW_KEY_P, "key.categories.ftbteams");
    private static final MenuBackdrop backdrop = new MenuBackdrop();
    private static final MenuGlass glass = new MenuGlass();
    private static final MenuMotion motion = new MenuMotion();
    private static final Tab[] tabs = Tab.values();
    private static ClientLevel world;
    private static double centerX;
    private static double centerZ;
    private static Tab lastTab;
    private static Screen renderedScreen;
    private static Screen nativeBookScreen;
    private static AuramSystemScreen systemScreen;
    private static PauseScreen advancedPause;
    private static boolean openingNativeBook;
    private static long fadeStart;
    private static int capturedMouseButton = -1;

    private AuramMenu() {}

    enum Tab {
        SYSTEM("gui.auram.menu.system", "", "menu_gear", false),
        BOOKS("gui.auram.menu.books", BOOKS_BINDING, "menu_books", false),
        MAP("gui.auram.menu.map", "key.ftbchunks.map", "menu_map", true),
        JOURNAL("gui.auram.menu.journal", "key.ftbquests.quests", "menu_journal", true),
        SKILLS("gui.auram.menu.skills", "key.adapt.open_skills", "menu_skills", true),
        SOCIAL("gui.auram.menu.social", SOCIAL_BINDING, "menu_social", false),
        ADVANCEMENTS("gui.advancements", "key.advancements", "menu_trophy", false);

        private final Component title;
        private final String binding;
        private final ResourceLocation icon;
        private final boolean showLabel;

        Tab(String titleKey, String binding, String icon, boolean showLabel) {
            title = Component.translatable(titleKey);
            this.binding = binding;
            this.icon = new ResourceLocation(Auram.MODID, "textures/gui/" + icon + ".png");
            this.showLabel = showLabel;
        }
    }

    private static Tab tab(Screen screen) {
        if (screen == nativeBookScreen) return null;
        if (screen instanceof BooksScreen) return Tab.BOOKS;
        if (screen instanceof AuramSystemScreen) return Tab.SYSTEM;
        if (screen instanceof AdvancementsScreen) return Tab.ADVANCEMENTS;
        if (screen instanceof SkillsStatus) return Tab.SKILLS;
        if (MenuIntegrations.loaded(Tab.SOCIAL)
                && (screen instanceof FtbSocialMenu.Loading || FtbSocialMenu.matches(screen))) return Tab.SOCIAL;
        if (MenuIntegrations.loaded(Tab.MAP) && FtbMapMenu.matches(screen)) return Tab.MAP;
        if (MenuIntegrations.loaded(Tab.JOURNAL) && MenuIntegrations.isJournal(screen)) return Tab.JOURNAL;
        if (MenuIntegrations.loaded(Tab.SKILLS) && MenuIntegrations.isSkillScreen(screen)) return Tab.SKILLS;
        return null;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void opening(ScreenEvent.Opening event) {
        var client = Minecraft.getInstance();
        if (MenuIntegrations.loaded(Tab.MAP) && FtbMapMenu.restricted(event.getNewScreen(), client.player)) {
            event.setCanceled(true);
            return;
        }
        if (openingNativeBook) {
            nativeBookScreen = event.getNewScreen();
            return;
        }
        if (event.getCurrentScreen() == nativeBookScreen && event.getNewScreen() != nativeBookScreen) nativeBookScreen = null;
        if (MenuIntegrations.loaded(Tab.SOCIAL) && FtbSocialMenu.ignoreDelayedOpen(client, event.getNewScreen())) {
            event.setCanceled(true);
            return;
        }
        if (systemScreen != null) {
            if (event.getCurrentScreen() == systemScreen) {
                if (systemScreen.captureGraphicsReplacement(event.getNewScreen())
                        || event.getNewScreen() == systemScreen && systemScreen.dismissSection()) {
                    event.setCanceled(true);
                    return;
                }
            } else if (systemScreen.ownsPane(event.getNewScreen())) {
                event.setNewScreen(systemScreen);
            }
        }
        if (client.level != null && client.player != null && event.getNewScreen() instanceof PauseScreen pause
                && pause != advancedPause && ((PauseScreenAccess) pause).auram$hasPauseMenu()) {
            systemScreen = new AuramSystemScreen(pause);
            event.setNewScreen(systemScreen);
        }
        if (ZeroDimension.contains(client.level)) {
            Tab requested = tab(event.getNewScreen());
            if (requested != null && requested != Tab.SYSTEM) {
                event.setCanceled(true);
                return;
            }
        }
        if (event.getNewScreen() != null && event.getNewScreen().getClass() == AdvancementsScreen.class
                && client.player != null && client.level != null) {
            event.setNewScreen(new AuramAdvancementsScreen(client.player.connection.getAdvancements()));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void adaptPageOpening(ScreenEvent.Opening event) {
        if (Minecraft.getInstance().level != null && MenuIntegrations.loaded(Tab.SKILLS)) {
            AdaptBookMotion.screenChange(event.getCurrentScreen(), event.getNewScreen());
        }
    }

    static void openNativeBook(Runnable action) {
        openingNativeBook = true;
        try {
            action.run();
        } finally {
            openingNativeBook = false;
        }
    }

    public static boolean isSystem(Screen screen) {
        return screen instanceof AuramSystemScreen
                || screen instanceof PauseScreen && ((PauseScreenAccess) screen).auram$hasPauseMenu();
    }

    public static boolean allowsSettingsInput(Screen screen) {
        return screen instanceof AuramSystemScreen system && system.hasKeyboardSettings();
    }

    public static boolean captureInputKey(Screen screen, int key, int scan, int action, int modifiers) {
        return screen instanceof AuramSystemScreen system && system.captureInputKey(key, scan, action, modifiers);
    }

    static void openAdvancedPause(PauseScreen screen) {
        advancedPause = screen;
        Minecraft.getInstance().setScreen(screen);
    }

    static boolean coversWorld() {
        var client = Minecraft.getInstance();
        return world != null && client.level == world && client.player != null
                && renderedScreen == client.screen && isSystem(renderedScreen) && motion.openingFinished();
    }

    private static boolean active(Screen screen) {
        var client = Minecraft.getInstance();
        return screen == client.screen && client.player != null && client.level != null;
    }

    public static boolean hasTabs(Screen screen) {
        return active(screen) && tab(screen) != null;
    }

    public static boolean holdsXpNotifications() {
        var client = Minecraft.getInstance();
        if (client.player == null || client.level == null) return false;
        if (client.screen == null) return motion.isClosing(client);
        // The menu session also covers native child screens such as Options.
        return client.level == world || hasTabs(client.screen);
    }

    public static boolean isJournalGui(Object gui) {
        var client = Minecraft.getInstance();
        return client.level != null && !openingNativeBook
                && (nativeBookScreen == null || client.screen != nativeBookScreen) && MenuIntegrations.isJournalGui(gui);
    }

    public static MapMenuView mapView() {
        return backdrop.view();
    }

    private static boolean available(Minecraft client, Tab tab) {
        if (ZeroDimension.contains(client.level)) return tab == Tab.SYSTEM;
        if (!MenuIntegrations.loaded(tab)) return false;
        return switch (tab) {
            case MAP -> FtbMapMenu.available(client.player);
            case SOCIAL -> FtbSocialMenu.available();
            default -> true;
        };
    }

    @SubscribeEvent
    public static void prepare(ScreenEvent.Render.Pre event) {
        if (!active(event.getScreen())) return;
        var currentTab = tab(event.getScreen());
        if (currentTab == null) return;
        var client = Minecraft.getInstance();
        long now = System.nanoTime();
        if (world != client.level) {
            reset(client);
            world = client.level;
            centerX = client.player.getX();
            centerZ = client.player.getZ();
            motion.startOpen(now);
        }
        if (lastTab != currentTab) {
            fadeStart = lastTab != null ? now : 0;
            lastTab = currentTab;
        }
        backdrop.prepare(client, available(client, Tab.MAP), centerX, centerZ,
                event.getScreen().width, event.getScreen().height, now);
        motion.captureOpening(client, event.getGuiGraphics(), now);
        if (currentTab == Tab.JOURNAL) {
            // FTB Quests opts out of the default screen background.
            backdrop.render(event.getGuiGraphics(), event.getScreen().width, event.getScreen().height, 1);
            MenuBackdrop.shadeCanvas(event.getGuiGraphics(), event.getScreen().width);
        } else if (currentTab == Tab.SOCIAL) {
            var screen = event.getScreen();
            var graphics = event.getGuiGraphics();
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, -300);
            backdrop.render(graphics, screen.width, screen.height, 1);
            MenuBackdrop.shadeCanvas(graphics, screen.width);
            graphics.flush();
            graphics.pose().popPose();
            FtbSocialMenu.drawUnderDialog(screen, graphics, event.getPartialTick());
        }
    }

    public static boolean renderZeroSystemBackground(Screen screen, GuiGraphics graphics) {
        var client = Minecraft.getInstance();
        if (!ZeroDimension.contains(client.level) || !isSystem(screen)) return false;
        glass.drawWhole(client, graphics, screen.width, screen.height);
        graphics.fillGradient(0, 0, screen.width, screen.height, 0x380b1324, 0x71040916);
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void background(ScreenEvent.BackgroundRendered event) {
        if (!active(event.getScreen())) return;
        var currentTab = tab(event.getScreen());
        if (currentTab == Tab.SYSTEM && ZeroDimension.contains(Minecraft.getInstance().level)) return;
        if (currentTab == Tab.SYSTEM || currentTab == Tab.SKILLS || currentTab == Tab.BOOKS) {
            backdrop.render(event.getGuiGraphics(), event.getScreen().width, event.getScreen().height, 1.0F);
            if (currentTab == Tab.BOOKS) MenuBackdrop.shadeCanvas(event.getGuiGraphics(), event.getScreen().width);
        }
        if (currentTab == Tab.SKILLS && MenuIntegrations.isSkillScreen(event.getScreen())) {
            var client = Minecraft.getInstance();
            var window = client.getWindow();
            int x = (int) (client.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth());
            int y = (int) (client.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight());
            AdaptSkillTree.render(event.getScreen(), event.getGuiGraphics(), x, y);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void renderTabs(ScreenEvent.Render.Post event) {
        var screen = event.getScreen();
        if (!active(screen)) return;
        var selected = tab(screen);
        if (selected == null) return;
        var client = Minecraft.getInstance();
        var graphics = event.getGuiGraphics();
        boolean bookClosing = selected == Tab.SKILLS && MenuIntegrations.loaded(Tab.SKILLS)
                && AdaptBookMotion.drawClosing(screen, graphics);
        float cover = MenuMotion.cover(fadeStart, System.nanoTime());
        if (cover > 0) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 1000);
            backdrop.render(graphics, screen.width, screen.height, cover);
            graphics.pose().popPose();
        }

        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 1100);
        boolean book = selected == Tab.SKILLS && AdaptBookViewport.showsBook(MenuIntegrations.skillContent(screen));
        glass.drawTop(client, graphics, screen.width, screen.height, BAR_HEIGHT, !book && !bookClosing);
        graphics.hLine(0, screen.width - 1, BAR_HEIGHT - 1, 0xff354956);

        boolean enabled = !nativeModal(screen, selected);
        Component tooltip = null;
        for (var slot : tabSlots(client, screen.width)) {
            boolean hovered = enabled && slot.contains(event.getMouseX(), event.getMouseY());
            drawTab(graphics, client, slot, slot.tab() == selected, hovered);
            if (hovered && slot.needsTooltip()) tooltip = slot.tab().title;
        }
        if (screen instanceof AuramSystemScreen system && system.hasSoundDialog()) {
            graphics.fill(0, 0, screen.width, BAR_HEIGHT, 0xb0081018);
        }
        if (screen instanceof AuramAdvancementsScreen advancements) {
            advancements.renderCategoryRail(graphics, event.getMouseX(), event.getMouseY());
        }
        if (tooltip != null) {
            graphics.renderTooltip(client.font, tooltip, event.getMouseX(), BAR_HEIGHT + 12);
        }
        graphics.pose().popPose();
        motion.drawOpening(graphics);
        renderedScreen = screen;
    }

    @SubscribeEvent
    public static void closing(ScreenEvent.Closing event) {
        if (event.getScreen() == renderedScreen && active(event.getScreen())) {
            if (tab(event.getScreen()) == Tab.SKILLS && MenuIntegrations.isSkillScreen(event.getScreen())) {
                AdaptSkillTree.suspend();
            }
            var client = Minecraft.getInstance();
            if (!ZeroDimension.contains(client.level)) motion.captureClosing(client);
            renderedScreen = null;
        }
    }

    public static void drawClosing(GuiGraphics graphics) {
        motion.drawClosing(Minecraft.getInstance(), graphics);
    }

    private static void drawTab(GuiGraphics graphics, Minecraft client, TabSlot slot,
                                boolean selected, boolean hovered) {
        int left = slot.left();
        int right = slot.right();
        int width = right - left;
        if (width == 0) return;

        int text = 0xd0dce4;
        if ((selected || hovered) && width > 4) {
            graphics.fillGradient(left + 2, 1, right - 2, BAR_HEIGHT - 1, 0x05308ca0,
                    selected ? 0x633aa2aa : 0x3a54b3ba);
            int underlineInset = Math.min(9, (width - 1) / 2);
            graphics.hLine(left + underlineInset, right - 1 - underlineInset, BAR_HEIGHT - 2,
                    selected ? 0xff9feee5 : 0x9059bec1);
            if (width > 26) {
                graphics.hLine(left + 13, right - 14, BAR_HEIGHT - 3, selected ? 0x55a6ede4 : 0x3059bec1);
            }
            text = selected ? 0xe6fffa : 0xffffff;
        }

        int iconSize = Math.min(ICON_SIZE, width);
        int labelWidth = slot.label() == null ? 0 : LABEL_ICON_GAP + client.font.width(slot.label());
        int iconX = left + (width - iconSize - labelWidth) / 2;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.blit(slot.tab().icon, iconX, (BAR_HEIGHT - iconSize) / 2, iconSize, iconSize,
                0, 0, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);
        RenderSystem.disableBlend();
        if (slot.label() != null) {
            graphics.drawString(client.font, slot.label(), iconX + iconSize + LABEL_ICON_GAP,
                    (BAR_HEIGHT - client.font.lineHeight) / 2, text);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void mouseDown(ScreenEvent.MouseButtonPressed.Pre event) {
        var screen = event.getScreen();
        if (!active(screen)) return;
        if (screen instanceof AuramSystemScreen system && system.hasInputOverlay()
                && !system.paneUnderMouse(event.getMouseX(), event.getMouseY())) {
            event.setCanceled(true);
            capturedMouseButton = event.getButton();
            system.backInput();
            return;
        }
        var selected = tab(screen);
        if (selected == null || nativeModal(screen, selected)) return;
        var client = Minecraft.getInstance();
        if (event.getMouseY() < 0 || event.getMouseY() >= BAR_HEIGHT) {
            if (event.isCanceled()) return;
            if (screen instanceof AuramSystemScreen system && system.paneUnderMouse(event.getMouseX(), event.getMouseY())) return;
            var target = boundTab(client, key -> key.matchesMouse(event.getButton()) && key.getKeyModifier().isActive(null));
            if (target != null) {
                event.setCanceled(true);
                capturedMouseButton = event.getButton();
                openTab(client, selected, target);
            } else if (selected == Tab.SKILLS && MenuIntegrations.loaded(Tab.SKILLS) && AdaptBookMotion.opening(screen)) {
                event.setCanceled(true);
                capturedMouseButton = event.getButton();
            } else if (selected == Tab.SKILLS && AdaptSkillTree.press(screen, event.getMouseX(), event.getMouseY(), event.getButton())) {
                event.setCanceled(true);
            }
            return;
        }
        if (screen instanceof AuramAdvancementsScreen advancements) advancements.dismissCategoryRail();
        event.setCanceled(true);
        capturedMouseButton = event.getButton();
        if (event.getButton() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return;

        for (var slot : tabSlots(client, screen.width)) {
            if (slot.contains(event.getMouseX(), event.getMouseY())) {
                openTab(client, selected, slot.tab());
                return;
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void mouseUp(ScreenEvent.MouseButtonReleased.Pre event) {
        if (capturedMouseButton == event.getButton()) {
            capturedMouseButton = -1;
            event.setCanceled(true);
        } else if (active(event.getScreen()) && tab(event.getScreen()) == Tab.SKILLS
                && AdaptSkillTree.release(event.getScreen(), event.getMouseX(), event.getMouseY(), event.getButton())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void mouseDrag(ScreenEvent.MouseDragged.Pre event) {
        if (capturedMouseButton == event.getMouseButton()
                || active(event.getScreen()) && tab(event.getScreen()) == Tab.SKILLS
                && AdaptSkillTree.drag(event.getScreen(), event.getMouseButton(), event.getDragX(), event.getDragY())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void mouseScroll(ScreenEvent.MouseScrolled.Pre event) {
        var screen = event.getScreen();
        if (!active(screen)) return;
        var selected = tab(screen);
        if (selected == null || nativeModal(screen, selected)) return;
        if (event.getMouseY() >= 0 && event.getMouseY() < BAR_HEIGHT
                || selected == Tab.SKILLS && (MenuIntegrations.loaded(Tab.SKILLS) && AdaptBookMotion.opening(screen)
                || AdaptSkillTree.scroll(screen, event.getMouseX(), event.getMouseY(), event.getScrollDelta()))) {
            event.setCanceled(true);
        }
    }

    static Component booksKeyLabel() {
        return BOOKS_KEY.isUnbound() || BOOKS_KEY.getKey().getType() == InputConstants.Type.MOUSE
                ? null : BOOKS_KEY.getTranslatedKeyMessage();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void menuKeys(ScreenEvent.KeyPressed.Pre event) {
        if (!active(event.getScreen())) return;
        var selected = tab(event.getScreen());
        if (selected == null) return;
        var client = Minecraft.getInstance();
        if (event.getKeyCode() == GLFW.GLFW_KEY_ESCAPE) {
            if (event.getScreen() instanceof AuramSystemScreen system) {
                event.setCanceled(true);
                system.escapePressed();
                return;
            }
            if (selected == Tab.MAP && FtbMapMenu.exitClaimMode(event.getScreen())) {
                event.setCanceled(true);
                return;
            }
            // Adapt handles prompts and parent pages before closing the Skills root.
            if (selected == Tab.SKILLS && !(event.getScreen() instanceof SkillsStatus)) return;
            // FTB closes the quest details or its top dialog before leaving the Journal.
            if ((selected == Tab.JOURNAL || selected == Tab.SOCIAL) && nativeModal(event.getScreen(), selected)) return;
            event.setCanceled(true);
            if (selected != Tab.SYSTEM || !OriginClient.resumePicker(client)) client.setScreen(null);
            return;
        }
        boolean cycle = event.getKeyCode() == GLFW.GLFW_KEY_TAB
                && (menuModifiers(event.getModifiers()) & GLFW.GLFW_MOD_CONTROL) != 0;
        if (event.getScreen() instanceof AuramSystemScreen system && system.editingText()) return;
        if (event.getScreen() instanceof BooksScreen books) {
            boolean booksKey = BOOKS_KEY.matches(event.getKeyCode(), event.getScanCode())
                    && matchesModifier(BOOKS_KEY, event.getModifiers());
            if (booksKey ? books.handleReopenKey() : books.useKey(event.getKeyCode(), event.getModifiers())) {
                event.setCanceled(true);
                return;
            }
            if (books.editingText() && !cycle) return;
        }
        if (tabShortcutsBlocked(event.getScreen(), selected)) return;
        var target = boundTab(client, key -> key.matches(event.getKeyCode(), event.getScanCode())
                && matchesModifier(key, event.getModifiers()));
        if (target != null) {
            event.setCanceled(true);
            openTab(client, selected, target);
            if (selected != Tab.BOOKS && target == Tab.BOOKS && client.screen instanceof BooksScreen books) {
                books.openedByKey(event.getKeyCode(), event.getScanCode());
            }
            return;
        }
        if (!cycle) return;
        int direction = (event.getModifiers() & GLFW.GLFW_MOD_SHIFT) == 0 ? 1 : -1;
        event.setCanceled(true);
        cycleTab(client, selected, direction);
    }

    public static boolean cycleControllerTabs(int direction) {
        var client = Minecraft.getInstance();
        var screen = client.screen;
        if (screen == null || !active(screen)) return false;
        var selected = tab(screen);
        if (selected == null || tabShortcutsBlocked(screen, selected)) return false;
        if (screen instanceof AuramSystemScreen system && (system.hasInputOverlay() || system.editingText())) return false;
        return cycleTab(client, selected, direction);
    }

    private static boolean cycleTab(Minecraft client, Tab selected, int direction) {
        var visible = visibleTabs(client);
        if (visible.size() < 2) return false;
        int current = visible.indexOf(selected);
        if (current < 0 && direction < 0) current = 0;
        openTab(client, selected, visible.get(Math.floorMod(current + direction, visible.size())));
        return true;
    }

    private static boolean tabShortcutsBlocked(Screen screen, Tab selected) {
        return nativeModal(screen, selected)
                || selected == Tab.SKILLS && AdaptSkillTree.editingText(screen)
                || selected == Tab.SOCIAL && FtbSocialMenu.editingText(screen);
    }

    private static Tab boundTab(Minecraft client, Predicate<KeyMapping> pressed) {
        for (var mapping : client.options.keyMappings) {
            for (var tab : tabs) {
                if (mapping.getName().equals(tab.binding) && available(client, tab) && pressed.test(mapping)) return tab;
            }
        }
        return null;
    }

    private static boolean matchesModifier(KeyMapping binding, int modifiers) {
        int mask = switch (binding.getKeyModifier()) {
            case SHIFT -> GLFW.GLFW_MOD_SHIFT;
            case CONTROL -> GLFW.GLFW_MOD_CONTROL;
            case ALT -> GLFW.GLFW_MOD_ALT;
            case NONE -> 0;
        };
        return mask == menuModifiers(modifiers);
    }

    private static int menuModifiers(int modifiers) {
        if (Minecraft.ON_OSX && (modifiers & GLFW.GLFW_MOD_SUPER) != 0) modifiers |= GLFW.GLFW_MOD_CONTROL;
        return modifiers & (GLFW.GLFW_MOD_SHIFT | GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_ALT);
    }

    private static boolean nativeModal(Screen screen, Tab tab) {
        return switch (tab) {
            case SYSTEM -> screen instanceof AuramSystemScreen system && (!system.mayLeavePane() || system.hasSoundDialog());
            case MAP, JOURNAL -> MenuIntegrations.nativeModal(screen);
            case SOCIAL -> FtbSocialMenu.hasDialog(screen) || MenuIntegrations.nativeModal(screen);
            default -> false;
        };
    }

    private static List<Tab> visibleTabs(Minecraft client) {
        return Arrays.stream(tabs).filter(tab -> available(client, tab)).toList();
    }

    private static List<TabSlot> tabSlots(Minecraft client, int width) {
        var visible = visibleTabs(client);
        var labeled = visible.stream().filter(tab -> tab.showLabel).toList();
        var slots = new ArrayList<TabSlot>(visible.size());
        Font font = client.font;
        boolean books = visible.contains(Tab.BOOKS);
        boolean social = visible.contains(Tab.SOCIAL);
        boolean advancements = visible.contains(Tab.ADVANCEMENTS);
        int leftIcons = books ? 2 : 1;
        int rightIcons = (social ? 1 : 0) + (advancements ? 1 : 0);
        int iconCount = leftIcons + rightIcons;
        int fullTextWidth = labeled.stream().mapToInt(tab -> font.width(tab.title)).sum();
        int labelChrome = ICON_SIZE + LABEL_ICON_GAP + 2 * LABEL_PADDING;
        int preferredLabelWidth = labeled.size() * labelChrome + fullTextWidth;
        int minIconWidth = Math.min(MIN_ICON_TAB_WIDTH, width / visible.size());
        int iconWidth = Mth.clamp((width - preferredLabelWidth - 2 * TAB_GAP) / iconCount, minIconWidth, ICON_TAB_WIDTH);
        int rightStart = width - rightIcons * iconWidth;
        slots.add(new TabSlot(Tab.SYSTEM, 0, iconWidth));
        if (books) slots.add(new TabSlot(Tab.BOOKS, iconWidth, 2 * iconWidth));

        if (!labeled.isEmpty()) {
            int left = leftIcons * iconWidth + TAB_GAP;
            int availableWidth = Math.max(0, rightStart - TAB_GAP - left);
            int chromeWidth = Math.min(labelChrome, availableWidth / labeled.size());
            int textBudget = Math.min(fullTextWidth, availableWidth - labeled.size() * chromeWidth);
            for (var tab : labeled) {
                int textWidth = font.width(tab.title);
                int labelWidth = fullTextWidth == 0 ? 0 : textBudget * textWidth / fullTextWidth;
                int right = left + chromeWidth + labelWidth;
                boolean clipped = labelWidth < textWidth;
                FormattedCharSequence label = clipped ? fitLabel(font, tab.title, labelWidth) : tab.title.getVisualOrderText();
                slots.add(new TabSlot(tab, left, right, label, clipped));
                left = right;
            }
        }

        if (social) slots.add(new TabSlot(Tab.SOCIAL, rightStart, rightStart + iconWidth));
        if (advancements) slots.add(new TabSlot(Tab.ADVANCEMENTS, width - iconWidth, width));
        return slots;
    }

    private static FormattedCharSequence fitLabel(Font font, Component title, int width) {
        int ellipsisWidth = font.width(ELLIPSIS);
        if (width < ellipsisWidth) return null;
        return Language.getInstance().getVisualOrder(FormattedText.composite(
                font.substrByWidth(title, width - ellipsisWidth), ELLIPSIS));
    }

    private record TabSlot(Tab tab, int left, int right, FormattedCharSequence label, boolean needsTooltip) {
        TabSlot(Tab tab, int left, int right) {
            this(tab, left, right, null, true);
        }

        boolean contains(double x, double y) {
            return x >= left && x < right && y >= 0 && y < BAR_HEIGHT;
        }
    }

    private static void openTab(Minecraft client, Tab selected, Tab target) {
        if (!available(client, target)) return;
        if (selected == target && (target != Tab.SOCIAL || !FtbSocialMenu.canRetry(client.screen))) return;
        if (client.screen instanceof AuramSystemScreen system) system.leavePane(() -> switchTab(client, target));
        else switchTab(client, target);
    }

    private static void switchTab(Minecraft client, Tab target) {
        client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
        switch (target) {
            case SYSTEM -> client.setScreen(new PauseScreen(true));
            case BOOKS -> client.setScreen(new BooksScreen());
            case MAP -> FtbMapMenu.open();
            case JOURNAL -> MenuIntegrations.openJournal();
            case SKILLS -> {
                var result = MenuIntegrations.openSkills();
                if (result != MenuIntegrations.SkillsResult.OPEN) client.setScreen(new SkillsStatus(result));
            }
            case SOCIAL -> FtbSocialMenu.open(client);
            case ADVANCEMENTS -> client.setScreen(new AuramAdvancementsScreen(client.player.connection.getAdvancements()));
        }
    }

    @Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class KeyRegistration {
        @SubscribeEvent
        public static void register(RegisterKeyMappingsEvent event) {
            event.register(BOOKS_KEY);
            BookNetwork.setReceiver(CarriedBookOpening::receive);
            BookLibraryNetwork.setReceivers(BookLibraryClient::preview, BookLibraryClient::opened, BookLibraryClient::held);
            if (MenuIntegrations.loaded(Tab.SOCIAL)) event.register(SOCIAL_KEY);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void menuKeyInWorld(InputEvent.Key event) {
        if (event.getAction() != GLFW.GLFW_PRESS) return;
        var client = Minecraft.getInstance();
        if (BOOKS_KEY.matches(event.getKey(), event.getScanCode()) && matchesModifier(BOOKS_KEY, event.getModifiers())
                && openFromGame(client, Tab.BOOKS, BOOKS_KEY) && client.screen instanceof BooksScreen books) {
            books.openedByKey(event.getKey(), event.getScanCode());
        } else if (SOCIAL_KEY.matches(event.getKey(), event.getScanCode())) {
            openFromGame(client, Tab.SOCIAL, SOCIAL_KEY);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void menuMouseInWorld(InputEvent.MouseButton.Post event) {
        if (event.getAction() != GLFW.GLFW_PRESS) return;
        var client = Minecraft.getInstance();
        if (BOOKS_KEY.matchesMouse(event.getButton())) openFromGame(client, Tab.BOOKS, BOOKS_KEY);
        else if (SOCIAL_KEY.matchesMouse(event.getButton())) openFromGame(client, Tab.SOCIAL, SOCIAL_KEY);
    }

    private static boolean openFromGame(Minecraft client, Tab tab, KeyMapping binding) {
        if (client.screen != null || client.player == null || !available(client, tab) || !binding.consumeClick()) return false;
        openTab(client, null, tab);
        return true;
    }

    @SubscribeEvent
    public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        CarriedBookOpening.disconnect();
        BookLibraryClient.disconnect();
        nativeBookScreen = null;
        systemScreen = null;
        advancedPause = null;
        if (MenuIntegrations.loaded(Tab.SOCIAL)) FtbSocialMenu.disconnect();
    }

    @SubscribeEvent
    public static void closeRestrictedMap(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !MenuIntegrations.loaded(Tab.MAP)) return;
        var client = Minecraft.getInstance();
        if (FtbMapMenu.restricted(client.screen, client.player)) client.setScreen(null);
    }

    @SubscribeEvent
    public static void bookLibraryTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) BookLibraryClient.tick();
    }

    @SubscribeEvent
    public static void stopRenderingBooks(net.minecraftforge.event.entity.EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof net.minecraft.world.entity.player.Player player) {
            BookLibraryClient.forget(player);
        }
    }

    @SubscribeEvent
    public static void clearAfterMenu(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || world == null) return;
        var client = Minecraft.getInstance();
        if (client.level != world || client.screen == null) {
            systemScreen = null;
            advancedPause = null;
            reset(client);
        }
    }

    private static void reset(Minecraft client) {
        backdrop.close(client);
        if (MenuIntegrations.loaded(Tab.SKILLS)) {
            AdaptSkillTree.reset();
            AdaptBookMotion.reset();
        }
        world = null;
        lastTab = null;
        renderedScreen = null;
        fadeStart = 0;
        capturedMouseButton = -1;
    }

    private static final class SkillsStatus extends Screen {
        private final long expires = System.nanoTime() + 4_000_000_000L;
        private long nextCheck;
        private MenuIntegrations.SkillsResult result;

        private SkillsStatus(MenuIntegrations.SkillsResult result) {
            super(Tab.SKILLS.title);
            this.result = result;
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }

        @Override
        public void tick() {
            long now = System.nanoTime();
            if (result != MenuIntegrations.SkillsResult.WAITING || now < nextCheck) return;
            nextCheck = now + 500_000_000L;
            result = MenuIntegrations.openSkills();
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            renderBackground(graphics);
            String message = switch (result) {
                case OPEN, WAITING -> System.nanoTime() < expires ? "opening_skills" : "skills_unavailable";
                case DISABLED -> "skills_disabled";
                case UNAVAILABLE -> "skills_unavailable";
            };
            graphics.drawCenteredString(font, Component.translatable("gui.auram.menu." + message),
                    width / 2, height / 2, 0xe6fffa);
        }
    }
}
