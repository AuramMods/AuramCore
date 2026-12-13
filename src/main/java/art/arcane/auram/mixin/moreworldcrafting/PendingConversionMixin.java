package art.arcane.auram.mixin.moreworldcrafting;

import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
        "com.xiaoyu.more_world_crafting.crafting.ExplosionConversionManager"
}, remap = false)
abstract class PendingConversionMixin {
    @Redirect(method = "processConversions", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/server/level/ServerLevel;m_8583_()Ljava/lang/Iterable;"), require = 1)
    private static Iterable<?> auram$pendingItem(ServerLevel level, @Local Map.Entry<UUID, ?> pending) {
        // All four managers key each entry by the UUID stored in its ConversionData.
        var entity = level.getEntity(pending.getKey());
        return entity == null ? List.of() : List.of(entity);
    }
}
