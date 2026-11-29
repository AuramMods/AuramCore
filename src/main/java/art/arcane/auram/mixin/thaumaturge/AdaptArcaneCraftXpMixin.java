package art.arcane.auram.mixin.thaumaturge;

import art.arcane.auram.compat.thaumcraft.ThaumcraftGameplayXp;
import com.leclowndu93150.thaumaturge.api.transaction.RootCommitJournal;
import com.leclowndu93150.thaumaturge.content.workbench.ArcaneCraftingTransactions;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ArcaneCraftingTransactions.class, remap = false)
abstract class AdaptArcaneCraftXpMixin {
    @WrapOperation(method = "run", at = @At(value = "NEW",
            target = "(Ljava/lang/Runnable;)Lcom/leclowndu93150/thaumaturge/api/transaction/RootCommitJournal;"))
    private static RootCommitJournal auram$awardAfterCommit(Runnable nativeCompletion,
                                                            Operation<RootCommitJournal> original,
                                                            @Local(argsOnly = true) ServerPlayer player,
                                                            @Local(ordinal = 1) ItemStack output) {
        return original.call((Runnable) () -> {
            nativeCompletion.run();
            ThaumcraftGameplayXp.arcaneCraft(player, output);
        });
    }
}
