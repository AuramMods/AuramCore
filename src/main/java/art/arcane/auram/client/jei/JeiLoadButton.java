package art.arcane.auram.client.jei;

import art.arcane.auram.Auram;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class JeiLoadButton extends Button {
    private static final int MARGIN = 4;
    private static final int HEIGHT = 20;
    private final AbstractContainerScreen<?> screen;

    private JeiLoadButton(AbstractContainerScreen<?> screen) {
        super(Button.builder(Component.translatable("auram.jei.load_asap"), button -> JeiStartWork.requestFastMode())
                .size(112, HEIGHT));
        this.screen = screen;
        updateLayout();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void addToContainer(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof AbstractContainerScreen<?> screen && JeiStartWork.canRequestFastMode()) {
            event.addListener(new JeiLoadButton(screen));
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        updateLayout();
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        updateLayout();
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean isActive() {
        return super.isActive() && JeiStartWork.canRequestFastMode();
    }

    private void updateLayout() {
        int left = Math.max(0, screen.getGuiLeft() + screen.getXSize());
        int available = screen.width - left - MARGIN * 2;
        int minimum = screen.getMinecraft().font.width(getMessage()) + 12;
        visible = active = JeiStartWork.canRequestFastMode() && available >= minimum;
        if (!visible) return;
        setWidth(Math.min(available, Math.max(112, minimum)));
        setX(left + (screen.width - left - getWidth()) / 2);
        setY((screen.height - HEIGHT) / 2);
    }
}
