package art.arcane.auram.client.creative;

import art.arcane.auram.Auram;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class CreativeSidebarEvents {
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void init(ScreenEvent.Init.Post event) {
        var bar = CreativeSidebarScreen.of(event.getScreen());
        if (bar == null) return;
        Button dark = null;
        for (var listener : java.util.List.copyOf(event.getListenersList())) {
            if (listener instanceof Button button && button.getMessage().getContents() instanceof TranslatableContents text
                    && text.getKey().equals("gui.darkmodeeverywhere.dark_mode")) {
                if (dark == null) dark = button;
                else event.removeListener(button);
            }
        }
        if (dark != null) bar.darkMode(dark);
    }

    @SubscribeEvent
    public static void render(ScreenEvent.Render.Post event) {
        var bar = CreativeSidebarScreen.of(event.getScreen());
        if (bar != null) bar.render(event.getGuiGraphics(), event.getMouseX(), event.getMouseY(), event.getPartialTick());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void press(ScreenEvent.MouseButtonPressed.Pre event) {
        var bar = CreativeSidebarScreen.of(event.getScreen());
        if (bar != null && bar.click(event.getMouseX(), event.getMouseY(), event.getButton())) {
            event.getScreen().setFocused(bar.search().isFocused() ? bar.search() : null);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void release(ScreenEvent.MouseButtonReleased.Pre event) {
        var bar = CreativeSidebarScreen.of(event.getScreen());
        if (bar != null && bar.release(event.getButton())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void scroll(ScreenEvent.MouseScrolled.Pre event) {
        var bar = CreativeSidebarScreen.of(event.getScreen());
        if (bar != null && bar.scroll(event.getMouseX(), event.getMouseY(), event.getScrollDelta())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void key(ScreenEvent.KeyPressed.Pre event) {
        var bar = CreativeSidebarScreen.of(event.getScreen());
        if (bar == null || !bar.search().isFocused()) return;
        int key = event.getKeyCode();
        if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_TAB)
            event.getScreen().setFocused(null);
        else bar.search().keyPressed(key, event.getScanCode(), event.getModifiers());
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void keyReleased(ScreenEvent.KeyReleased.Pre event) {
        var bar = CreativeSidebarScreen.of(event.getScreen());
        if (bar != null && bar.search().isFocused()) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void character(ScreenEvent.CharacterTyped.Pre event) {
        var bar = CreativeSidebarScreen.of(event.getScreen());
        if (bar != null && bar.search().isFocused()) {
            bar.search().charTyped(event.getCodePoint(), event.getModifiers());
            event.setCanceled(true);
        }
    }
}
