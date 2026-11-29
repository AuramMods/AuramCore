package art.arcane.auram.mixin.botania;

import art.arcane.auram.compat.botania.BotaniaGameplayXp;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ServerPlayer.class)
abstract class NativeRecipeXpMixin {
    @Inject(method = "triggerRecipeCrafted", at = @At("TAIL"))
    private void auram$awardBotaniaRecipe(Recipe<?> recipe, List<ItemStack> stacks, CallbackInfo ci) {
        BotaniaGameplayXp.nativeRecipe((ServerPlayer) (Object) this, recipe, stacks);
    }
}
