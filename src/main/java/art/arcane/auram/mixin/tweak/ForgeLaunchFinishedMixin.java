package art.arcane.auram.mixin.tweak;

import art.arcane.auram.client.launch.LaunchProgress;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import net.minecraftforge.client.loading.ClientModLoader;
import net.minecraftforge.fml.LoadingFailedException;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ClientModLoader.class, remap = false)
abstract class ForgeLaunchFinishedMixin {
    @Shadow private static LoadingFailedException error;

    @Inject(method = "begin", at = @At("HEAD"))
    private static void auram$ensureLaunchCollection(Minecraft client, PackRepository packs,
                                                     ReloadableResourceManager resources, CallbackInfo ci) {
        LaunchProgress.start(client.gameDirectory.toPath());
    }

    @Inject(method = "completeModLoading", at = @At("RETURN"))
    private static void auram$completeWithNotice(CallbackInfoReturnable<Boolean> ci) {
        if (!ci.getReturnValueZ()) return;
        if (error == null) LaunchProgress.finish();
        else LaunchProgress.abort();
    }
}
