package art.arcane.auram.mixin.skillassign;

import art.arcane.adapt.mod.platform.entity.ModPlayerRef;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.util.FakePlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ModPlayerRef.class, remap = false)
abstract class AdaptRealPlayerBindingMixin {
    @Inject(method = "rebind", at = @At("HEAD"), cancellable = true)
    private void auram$keepRealPlayer(ServerPlayer candidate, CallbackInfo ci) {
        // Ars Nouveau uses a Forge fake player with the caster's UUID to break blocks.
        if (candidate instanceof FakePlayer) ci.cancel();
    }
}
