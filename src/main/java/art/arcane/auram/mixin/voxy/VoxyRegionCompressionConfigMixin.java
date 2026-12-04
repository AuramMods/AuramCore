package art.arcane.auram.mixin.voxy;

import art.arcane.auram.storage.RegionCompression;
import net.minecraftforge.common.ForgeConfigSpec;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Pseudo
@Mixin(targets = "me.cortex.voxy.server.ServerVoxyConfig", remap = false)
abstract class VoxyRegionCompressionConfigMixin {
    @Inject(method = "get", at = @At("RETURN"))
    private void auram$readSingleplayerOption(ForgeConfigSpec.ConfigValue<?> option, CallbackInfoReturnable<Object> result) {
        if (result.getReturnValue() instanceof Boolean enabled && option.getPath().equals(List.of("singleplayerIdleGeneration"))) {
            RegionCompression.setVoxySingleplayer(enabled);
        }
    }
}
