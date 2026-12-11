package art.arcane.auram.mixin.thaumaturge;

import com.bawnorton.mixinsquared.TargetHandler;
import com.leclowndu93150.thaumaturge.content.blockentity.RegistryBlockEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Thaumaturge dispatches its own registry-aware callbacks before delegating to BlockEntity.
// At that super call, run the original Forge chain once and skip NeoBackports' second dispatch.
@Mixin(value = BlockEntity.class, priority = 1500)
abstract class RegistryBlockEntityBridgeMixin {
    @Unique private static final String NEO_BRIDGE = "net.nikdo53.neobackports.mixin.BlockEntityMixin";

    @TargetHandler(mixin = NEO_BRIDGE, name = "save", prefix = "wrapMethod")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, remap = false)
    private void auram$saveThaumaturgeBase(CompoundTag tag, Operation<Void> original, CallbackInfo ci) {
        if ((Object) this instanceof RegistryBlockEntity) {
            original.call(tag);
            ci.cancel();
        }
    }

    @TargetHandler(mixin = NEO_BRIDGE, name = "load", prefix = "wrapMethod")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, remap = false)
    private void auram$loadThaumaturgeBase(CompoundTag tag, Operation<Void> original, CallbackInfo ci) {
        if ((Object) this instanceof RegistryBlockEntity) {
            original.call(tag);
            ci.cancel();
        }
    }

    @TargetHandler(mixin = NEO_BRIDGE, name = "update", prefix = "wrapMethod")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, remap = false)
    private void auram$getThaumaturgeBaseUpdate(Operation<CompoundTag> original, CallbackInfoReturnable<CompoundTag> cir) {
        if ((Object) this instanceof RegistryBlockEntity) {
            cir.setReturnValue(original.call());
        }
    }
}
