package art.arcane.auram.mixin.bewitchment.progression;

import art.arcane.auram.compat.bewitchment.progression.WickedAdaptations;
import art.arcane.auram.compat.bewitchment.progression.WickedProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "moriyashiine.bewitchment.common.block.entity.GlyphBlockEntity", remap = false)
abstract class GlyphWorkMixin {
    @WrapOperation(method = "onUse", at = @At(value = "INVOKE",
            target = "Lmoriyashiine/bewitchment/common/block/entity/WitchAltarBlockEntity;drain(IZ)Z"))
    private boolean auram$discount(@Coerce Object altar, int amount, boolean simulate, Operation<Boolean> drain,
                                   @Local(argsOnly = true, ordinal = 0) LivingEntity caster) {
        return drain.call(altar, WickedAdaptations.reducedCost(caster, amount), simulate);
    }

    @Inject(method = "onUse", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lmoriyashiine/bewitchment/common/block/entity/GlyphBlockEntity;syncGlyph()V"))
    private void auram$schedule(Level level, BlockPos glyph, LivingEntity caster, InteractionHand hand,
                                LivingEntity sacrifice, CallbackInfo callback) {
        BlockEntity tile = (BlockEntity) (Object) this;
        WickedProgress.rememberCast(tile, caster, "glyph/" + auram$function(tile));
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lmoriyashiine/bewitchment/api/registry/RitualFunction;start(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/Container;Z)V"))
    private static void auram$completed(Level level, BlockPos pos, BlockState state, @Coerce Object glyph,
                                        CallbackInfo callback) {
        if (level instanceof ServerLevel && glyph instanceof BlockEntity tile) {
            String function = auram$function(tile);
            if (!function.isEmpty()) WickedProgress.ritual(tile, function);
        }
    }

    @Unique
    private static String auram$function(BlockEntity glyph) {
        CompoundTag state = glyph.saveWithoutMetadata();
        var id = ResourceLocation.tryParse(state.getString("RitualFunction"));
        return id == null ? "" : WickedProgress.path(id);
    }
}
