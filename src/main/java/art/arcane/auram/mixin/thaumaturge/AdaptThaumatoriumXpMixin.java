package art.arcane.auram.mixin.thaumaturge;

import art.arcane.auram.compat.thaumcraft.ThaumcraftGameplayXp;
import com.leclowndu93150.thaumaturge.content.essentia.thaumatorium.BlockEntityThaumatorium;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BlockEntityThaumatorium.class, remap = false)
abstract class AdaptThaumatoriumXpMixin {
    @WrapOperation(method = "credit", at = @At(value = "INVOKE",
            target = "Lcom/leclowndu93150/thaumaturge/content/research/ResearchProgressionEvents;recordCrafted(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V"))
    private void auram$awardAttributedAlchemy(ServerPlayer player, ItemStack output, Operation<Void> original) {
        original.call(player, output);
        ThaumcraftGameplayXp.thaumatorium(player, output);
    }
}
