package art.arcane.auram.mixin.clientmodel;

import art.arcane.auram.client.settings.SoundConfigPath;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.loading.FMLPaths;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Pseudo
@Mixin(targets = "org.orecruncher.dsurround.config.libraries.impl.SoundLibrary", remap = false)
abstract class DynamicSurroundingsSoundConfigMixin {
    @Shadow @Final private Map<?, ?> individualSoundConfiguration;
    @Shadow @Final private Set<?> blockedSounds;
    @Shadow @Final private Set<?> culledSounds;
    @Shadow @Final private List<?> startupSounds;

    @ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE",
            target = "Ljava/nio/file/Path;resolve(Ljava/lang/String;)Ljava/nio/file/Path;"))
    private Path auram$usePackSoundConfig(Path legacy) {
        try {
            return SoundConfigPath.relocate(FMLPaths.CONFIGDIR.get(), legacy);
        } catch (IOException ex) {
            LogUtils.getLogger().warn("Could not move individual sound rules into Auram's config", ex);
            return legacy;
        }
    }

    @Inject(method = "postProcess", at = @At("HEAD"))
    private void auram$rebuildRuleIndexes(CallbackInfo ci) {
        // Native save and reload both rebuild these indexes from the active config.
        individualSoundConfiguration.clear();
        blockedSounds.clear();
        culledSounds.clear();
        startupSounds.clear();
    }
}
