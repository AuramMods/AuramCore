package art.arcane.auram.client.creative;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

public interface CreativeSidebarScreen {
    CreativeSidebar auram$sidebar();

    static CreativeSidebar of(Screen screen) {
        return screen instanceof CreativeSidebarScreen host ? host.auram$sidebar() : null;
    }

    static CreativeSidebar current() { return of(Minecraft.getInstance().screen); }
}
