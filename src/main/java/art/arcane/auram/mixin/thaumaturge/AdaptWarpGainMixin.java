package art.arcane.auram.mixin.thaumaturge;

import art.arcane.auram.compat.thaumcraft.ThaumcraftAdaptations;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.leclowndu93150.thaumaturge.content.warp.WarpManager;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.util.FakePlayer;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = WarpManager.class, remap = false)
abstract class AdaptWarpGainMixin {
    @WrapMethod(method = "addWarp")
    private static void auram$reduceWarpGain(ServerPlayer player, int amount, WarpType type, Operation<Void> original) {
        int applied = ThaumcraftAdaptations.incomingWarp(player, amount, type);
        original.call(player, applied, type);
        if (applied > 0 && !(player instanceof FakePlayer)) ThaumcraftAdaptations.markWarp(player);
    }
}
