package art.arcane.auram.mixin.ftbchunks;

import art.arcane.auram.map.client.MapBiomeBlend;
import dev.ftb.mods.ftbchunks.client.map.*;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.IdentityHashMap;

@Mixin(value = RenderMapImageTask.class, remap = false)
abstract class BiomeBlendMixin {
    @Shadow @Final private MapRegion region;
    @Unique private final IdentityHashMap<int[][], MapBiomeBlend> auram$planes = new IdentityHashMap<>();

    @Inject(method = "initColors", at = @At("RETURN"))
    private void auram$trackLayer(BiomeBlendMode mode, MapRegionData data, ColorsFromRegion source,
                                  CallbackInfoReturnable<int[][]> ci) {
        if (mode.getBlendRadius() == 0) return;
        int layer;
        if (source == ColorsFromRegion.GRASS) layer = 0;
        else if (source == ColorsFromRegion.FOLIAGE) layer = 1;
        else if (source == ColorsFromRegion.WATER) layer = 2;
        else return;
        int[][] plane = ci.getReturnValue();
        auram$planes.put(plane, new MapBiomeBlend(region, layer, mode, plane));
    }

    @Inject(method = "getColor", at = @At("HEAD"), cancellable = true)
    private void auram$reuseBlend(BiomeBlendMode mode, int[][] colors, int x, int z,
                                  CallbackInfoReturnable<Color4I> ci) {
        var layer = auram$planes.get(colors);
        if (layer != null) ci.setReturnValue(layer.color(x, z));
    }
}
