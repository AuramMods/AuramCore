package art.arcane.auram.mixin.arcanearchives;

import art.arcane.auram.compat.arcanearchives.ArchiveProgress;
import com.aranaira.arcanearchives.network.ArchiveDeviceBlockEntity;
import com.aranaira.arcanearchives.storage.StorageUpgradesMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(StorageUpgradesMenu.class)
abstract class ArchiveCapacityMixin {
    @Shadow(remap = false) @Final private BlockPos pos;
    @Shadow(remap = false) @Final private boolean tank;
    @Shadow(remap = false) public abstract boolean installed(int slot);
    @Shadow public abstract boolean stillValid(Player player);

    @Inject(method = "clicked", at = @At("TAIL"))
    private void auram$audit(int index, int button, ClickType type, Player actor, CallbackInfo ci) {
        if (actor instanceof ServerPlayer player && installed(2) && stillValid(player)
                && player.serverLevel().getBlockEntity(pos) instanceof ArchiveDeviceBlockEntity device
                && player.getUUID().equals(device.owner())) ArchiveProgress.auditedStorage(player, tank);
    }
}
