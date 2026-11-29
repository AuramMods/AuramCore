package art.arcane.auram.mixin.arsmagicalegacy.progression;

import art.arcane.auram.compat.ars.ArsProgress;
import com.github.minecraftschurlimods.arsmagicalegacy.api.spell.SpellCastResult;
import com.github.minecraftschurlimods.arsmagicalegacy.common.spell.Spell;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Spell.class, remap = false)
public class ArsCastMixin {
    @Inject(method = "cast", at = @At("RETURN"))
    private void auram$recordPaidCast(LivingEntity caster, Level level, int castingTicks, boolean consume,
                                     boolean awardXp, CallbackInfoReturnable<SpellCastResult> cir) {
        if (caster instanceof ServerPlayer player && consume && awardXp && cir.getReturnValue().isSuccess()) {
            ArsProgress.cast(player, ((Spell) (Object) this).isContinuous());
        }
    }
}
