package art.arcane.auram.mixin.thaumaturge;

import art.arcane.auram.compat.thaumcraft.ThaumcraftGameplayXp;
import com.leclowndu93150.thaumaturge.api.research.scan.ScanTarget;
import com.leclowndu93150.thaumaturge.api.research.scan.ScanningManager;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = ScanningManager.class, remap = false)
abstract class AdaptThaumometerXpMixin {
    @WrapMethod(method = "scan")
    private static void auram$scoreThaumometerScan(Player player, ScanTarget target, Operation<Void> original) {
        ThaumcraftGameplayXp.scan(player, () -> original.call(player, target));
    }
}
