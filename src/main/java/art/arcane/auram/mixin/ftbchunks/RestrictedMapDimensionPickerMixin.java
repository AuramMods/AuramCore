package art.arcane.auram.mixin.ftbchunks;

import art.arcane.auram.map.DimensionMapPolicy;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ftb.mods.ftbchunks.client.gui.LargeMapScreen;
import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collection;
import java.util.Map;

@Mixin(value = LargeMapScreen.class, remap = false)
abstract class RestrictedMapDimensionPickerMixin {
    @Inject(method = "openMap", at = @At("HEAD"), cancellable = true)
    private static void auram$blockRestrictedMapShortcut(CallbackInfo ci) {
        if (DimensionMapPolicy.blocked(Minecraft.getInstance().level)) ci.cancel();
    }

    @WrapOperation(method = "cycleVisibleDimension", at = @At(value = "INVOKE", target = "Ljava/util/Map;values()Ljava/util/Collection;"))
    private Collection<MapDimension> auram$hideRestrictedDimensions(Map<?, MapDimension> dimensions,
                                                                    Operation<Collection<MapDimension>> values) {
        return values.call(dimensions).stream().filter(map -> !DimensionMapPolicy.blocked(map.dimension)).toList();
    }
}
