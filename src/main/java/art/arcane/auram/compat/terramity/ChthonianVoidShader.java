package art.arcane.auram.compat.terramity;

import art.arcane.auram.Auram;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.logging.LogUtils;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ChthonianVoidShader {
    private static ShaderInstance current;

    private ChthonianVoidShader() {}

    @SubscribeEvent
    public static void registerShader(RegisterShadersEvent event) {
        if (!ModList.get().isLoaded("terramity")) return;

        current = null;
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    new ResourceLocation("terramity", "rendertype_chthonian_void"), DefaultVertexFormat.POSITION),
                    loaded -> current = loaded);
        } catch (IOException error) {
            LogUtils.getLogger().warn("Could not register Terramity's Chthonian Void shader", error);
        }
    }

    public static ShaderInstance current() {
        return current;
    }
}
