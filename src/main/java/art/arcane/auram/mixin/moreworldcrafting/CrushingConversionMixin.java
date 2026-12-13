package art.arcane.auram.mixin.moreworldcrafting;

import art.arcane.auram.compat.moreworldcrafting.ConversionEntityView;
import java.util.UUID;
import net.minecraft.world.entity.item.FallingBlockEntity;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = {
        "com.xiaoyu.more_world_crafting.crafting.CrushingConversionManager"
}, remap = false)
abstract class CrushingConversionMixin {
    @Redirect(method = "trackNewFallingBlocks", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/server/level/ServerLevel;m_8583_()Ljava/lang/Iterable;"), require = 1)
    private static Iterable<?> auram$fallingBlocks(ServerLevel level) {
        return ConversionEntityView.candidates(level, true);
    }

    @Redirect(method = "findNearbyItems", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/server/level/ServerLevel;m_8583_()Ljava/lang/Iterable;"), require = 1)
    private static Iterable<?> auram$itemCandidates(ServerLevel level) {
        return ConversionEntityView.candidates(level, false);
    }

    @Inject(method = "findFallingBlock", at = @At("HEAD"), cancellable = true, require = 1)
    private static void auram$trackedBlock(ServerLevel level, UUID id, CallbackInfoReturnable<FallingBlockEntity> cir) {
        var entity = level.getEntity(id);
        cir.setReturnValue(entity instanceof FallingBlockEntity block && !block.isRemoved() ? block : null);
    }
}
