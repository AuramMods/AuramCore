package art.arcane.auram.mixin.weather;

import art.arcane.auram.weather.client.CloudBlockMarker;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.TickEvent;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.List;

@Pseudo
@Mixin(targets = "twilightforest.client.CloudEvents", remap = false)
abstract class TwilightCloudScanMixin {
    @Shadow @Final private static List<?> RENDER_HELPER;
    @Unique private static boolean auram$absent;
    @Unique private static String auram$mode;
    @Unique private static long auram$started;

    @ModifyExpressionValue(method = "clientTick", at = @At(value = "INVOKE", ordinal = 1,
            target = "Ltwilightforest/TFConfig;getClientCloudBlockPrecipitationDistance()I"))
    private static int auram$scanDistance(int distance) {
        var file = java.nio.file.Path.of("bliss-vapor-input");
        try {auram$mode = java.nio.file.Files.exists(file) ? java.nio.file.Files.readString(file).trim() : "stock";}
        catch(java.io.IOException ex) {throw new RuntimeException(ex);}
        auram$started = System.nanoTime();
        auram$absent = false;
        if (auram$mode.equals("stock")) return distance;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        int radius = Minecraft.useFancyGraphics() ? 10 : 5;
        var center = BlockPos.containing(mc.gameRenderer.getMainCamera().getPosition());
        int low = Math.max(level.getMinBuildHeight(), center.getY() - radius);
        int high = Math.min(level.getMaxBuildHeight() - 1, center.getY() + radius + distance - 1);
        for (int z = (center.getZ()-radius)>>4; z <= (center.getZ()+radius)>>4; z++) {
            for (int x = (center.getX()-radius)>>4; x <= (center.getX()+radius)>>4; x++) {
                LevelChunk chunk = level.getChunkSource().getChunk(x,z,false);
                if (chunk == null || chunk.getClass() != LevelChunk.class) return distance;
                for (int y = low>>4; y <= high>>4; y++) {
                    var section = chunk.getSection(level.getSectionIndexFromSectionY(y));
                    if (section.maybeHas(s -> s.getBlock() instanceof CloudBlockMarker)) return distance;
                }
            }
        }
        auram$absent = true;
        // This distance is local to the scan that just cleared its helper list.
        return auram$mode.equals("proof") ? distance : -2 * radius;
    }

    @Inject(method = "clientTick", at = @At("RETURN"))
    private static void auram$record(TickEvent.ClientTickEvent event, CallbackInfo ci) {
        if (auram$started == 0) return;
        long ns = System.nanoTime()-auram$started;
        if (auram$absent && !RENDER_HELPER.isEmpty()) throw new AssertionError("Palette omitted precipitation");
        System.out.printf("QA_CLOUD mode=%s empty=%b columns=%d ns=%d epochMs=%d%n",auram$mode,auram$absent,RENDER_HELPER.size(),ns,System.currentTimeMillis());
        auram$started = 0;
    }
}
