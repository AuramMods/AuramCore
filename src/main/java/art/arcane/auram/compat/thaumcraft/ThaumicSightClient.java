package art.arcane.auram.compat.thaumcraft;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;

public final class ThaumicSightClient {
    private static boolean revealing;

    private ThaumicSightClient() {}

    public static void install() {
        ThaumicSight.setReceiver(enabled -> revealing = enabled);
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> revealing = false);
    }

    public static boolean revealsFor(LivingEntity wearer) {
        return revealing && wearer != null && wearer == Minecraft.getInstance().player;
    }
}
