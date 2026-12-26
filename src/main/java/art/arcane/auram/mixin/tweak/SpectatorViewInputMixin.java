package art.arcane.auram.mixin.tweak;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Watching another entity from outside is view only. First person keeps vanilla's click to switch targets. */
@Mixin(Minecraft.class)
public abstract class SpectatorViewInputMixin {
    @Shadow public LocalPlayer player;
    @Shadow @Final public Options options;
    @Shadow public abstract Entity getCameraEntity();

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void auram$skipAttack(CallbackInfoReturnable<Boolean> result) {
        if (auram$watchingFromOutside()) result.setReturnValue(false);
    }

    @ModifyVariable(method = "continueAttack", at = @At("HEAD"), argsOnly = true)
    private boolean auram$releaseAttack(boolean attacking) {
        return attacking && !auram$watchingFromOutside();
    }

    @Inject(method = {"startUseItem", "pickBlock"}, at = @At("HEAD"), cancellable = true)
    private void auram$skipUseAndPick(CallbackInfo callback) {
        if (auram$watchingFromOutside()) callback.cancel();
    }

    @Unique
    private boolean auram$watchingFromOutside() {
        return player.isSpectator() && getCameraEntity() != player && !options.getCameraType().isFirstPerson();
    }
}
