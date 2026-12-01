package art.arcane.auram.mixin.drugs;

import art.arcane.auram.origin.AristocratProgress;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "ivorius.psychedelicraft.entity.drug.PeyoteFlight", remap = false)
abstract class AristocratPeyoteFlightMixin {
    @Shadow private boolean granted;

    @Inject(method = "tick", at = @At("TAIL"))
    private void auram$recordPeyoteFlight(Player player, double intensity, CallbackInfo callback) {
        if (granted && player instanceof ServerPlayer server && !player.onGround() && player.getAbilities().flying) {
            AristocratProgress.prove(server, "PeyoteFlight");
        }
    }
}
