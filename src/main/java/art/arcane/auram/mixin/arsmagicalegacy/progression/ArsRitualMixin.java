package art.arcane.auram.mixin.arsmagicalegacy.progression;

import art.arcane.auram.compat.ars.ArsProgress;
import com.github.minecraftschurlimods.arsmagicalegacy.api.ritual.Context;
import com.github.minecraftschurlimods.arsmagicalegacy.api.ritual.Ritual;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Ritual.class, remap = false)
public class ArsRitualMixin {
    @Inject(method = "perform", at = @At("RETURN"))
    private void auram$recordCompletedRite(Player actor, ServerLevel level, BlockPos origin, Context context,
                                          CallbackInfoReturnable<Boolean> cir) {
        if (actor instanceof ServerPlayer player && cir.getReturnValue()) {
            ArsProgress.ritual(player, (Ritual) (Object) this);
        }
    }
}
