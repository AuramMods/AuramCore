package art.arcane.auram.mixin.malum.progression;

import art.arcane.auram.compat.malum.MalumProgress;
import com.sammy.malum.common.item.codex.EncyclopediaArcanaItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EncyclopediaArcanaItem.class)
public class CodexUseMixin {
    @Inject(method = "use", at = @At("RETURN"))
    private void auram$recordReading(Level level, Player actor, InteractionHand hand,
                                      CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        if (actor instanceof ServerPlayer player) MalumProgress.openedBook(player);
    }
}
