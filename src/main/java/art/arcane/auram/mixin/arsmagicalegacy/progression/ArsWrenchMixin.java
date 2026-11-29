package art.arcane.auram.mixin.arsmagicalegacy.progression;

import art.arcane.auram.compat.ars.ArsProgress;
import com.github.minecraftschurlimods.arsmagicalegacy.api.ArsMagicaAPI;
import com.github.minecraftschurlimods.arsmagicalegacy.common.block.altar.AltarCoreBlockEntity;
import com.github.minecraftschurlimods.arsmagicalegacy.common.item.CrystalWrenchItem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CrystalWrenchItem.class, remap = false)
public abstract class ArsWrenchMixin {
    @Shadow(remap = false)
    protected abstract BlockPos getSavedPos(ItemStack wrench);

    @Inject(method = "useOn", at = @At("RETURN"), remap = true)
    private void auram$recordEtheriumLink(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (!(context.getPlayer() instanceof ServerPlayer player) || context.isSecondaryUseActive()
                || !cir.getReturnValue().consumesAction()) return;
        var provider = getSavedPos(context.getItemInHand());
        var level = context.getLevel();
        if (provider != null && level.getBlockEntity(context.getClickedPos()) instanceof AltarCoreBlockEntity altar
                && altar.getBoundPositions().contains(provider)
                && ArsMagicaAPI.get().getEtheriumHelper().hasEtheriumProvider(level, provider)) {
            ArsProgress.linked(player);
        }
    }
}
