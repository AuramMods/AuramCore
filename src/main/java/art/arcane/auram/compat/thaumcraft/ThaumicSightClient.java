package art.arcane.auram.compat.thaumcraft;

import art.arcane.auram.client.adapt.InsightVisibility;
import art.arcane.auram.compat.adapt.OverlayPreference;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;

public final class ThaumicSightClient {
    private static int rank;

    private ThaumicSightClient() {}

    public static void install() {
        ThaumicSight.setReceiver(ThaumicSightClient::receiveRank);
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> receiveRank(0));
    }

    static void receiveRank(int level) { rank = level; }

    public static boolean revealsFor(LivingEntity wearer) {
        return rank >= 1 && wearer != null && wearer == Minecraft.getInstance().player;
    }

    public static boolean canSeeFluxRadar() {
        return rank >= OverlayPreference.FLUX_RADAR.requiredRank
                && InsightVisibility.overlayEnabled(OverlayPreference.FLUX_RADAR);
    }
}
