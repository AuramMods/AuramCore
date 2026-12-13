package art.arcane.auram.mixin.moreworldcrafting;

import art.arcane.auram.compat.moreworldcrafting.ConversionEntityView;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = {
        "com.xiaoyu.more_world_crafting.crafting.FluidConversionManager",
        "com.xiaoyu.more_world_crafting.crafting.FireConversionManager",
        "com.xiaoyu.more_world_crafting.crafting.VoidConversionManager",
        "com.xiaoyu.more_world_crafting.crafting.LightningConversionManager"
}, remap = false)
abstract class ItemConversionScanMixin {
    @Redirect(method = "tick", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/server/level/ServerLevel;m_8583_()Ljava/lang/Iterable;"), require = 1)
    private static Iterable<?> auram$itemCandidates(ServerLevel level) {
        return ConversionEntityView.candidates(level, false);
    }
}
