package art.arcane.auram.mixin.witchery;

import art.arcane.auram.compat.witchery.WitcheryAdaptations;
import art.arcane.auram.compat.witchery.WitcheryProgress;
import art.arcane.witchery.block.entity.AltarBlockEntity;
import art.arcane.witchery.block.entity.WitchesCauldronBlockEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = WitchesCauldronBlockEntity.class, remap = false)
abstract class CauldronBottlingMixin {
    @WrapOperation(method = "bottle", at = @At(value = "INVOKE",
            target = "Lart/arcane/witchery/block/entity/WitchesCauldronBlockEntity;bottlingTag(Lnet/minecraft/server/level/ServerLevel;)Lnet/minecraft/nbt/CompoundTag;"))
    private CompoundTag auram$rememberRecipe(WitchesCauldronBlockEntity cauldron, ServerLevel level,
                                            Operation<CompoundTag> original, @Share("recipe") LocalRef<CompoundTag> recipe) {
        CompoundTag tag = original.call(cauldron, level);
        recipe.set(tag);
        return tag;
    }

    @WrapOperation(method = "bottle", at = @At(value = "INVOKE",
            target = "Lart/arcane/witchery/block/entity/AltarBlockEntity;consumePower(F)Z"))
    private boolean auram$saveBrewPower(AltarBlockEntity altar, float power, Operation<Boolean> original,
                                       ServerPlayer player, InteractionHand hand, @Share("recipe") LocalRef<CompoundTag> recipe) {
        CompoundTag tag = recipe.get();
        int cost = tag != null && !tag.contains("FixedRitual")
                ? WitcheryAdaptations.reduced(player, WitcheryAdaptations.Perk.CAULDRON, (int) power) : (int) power;
        return original.call(altar, (float) cost);
    }

    @Inject(method = "bottle", at = @At("RETURN"))
    private void auram$recordCauldronServing(ServerPlayer player, InteractionHand hand, CallbackInfoReturnable<Boolean> cir,
                                           @Share("recipe") LocalRef<CompoundTag> recipe) {
        if (cir.getReturnValueZ()) WitcheryProgress.bottledCauldron(player, recipe.get());
    }
}
