package art.arcane.auram.compat.multipart;

import codechicken.multipart.block.TileMultipart;
import codechicken.multipart.util.PartRayTraceResult;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** The local player's crosshair hit, so CB acts on the part the selection box shows. */
final class MultipartClientTargeting {
    private MultipartClientTargeting() {}

    @Nullable
    static PartRayTraceResult current(TileMultipart tile, BlockPos pos, Player player) {
        Minecraft client = Minecraft.getInstance();
        return player == client.player ? MultipartTargeting.fromTarget(tile, pos, client.hitResult, player) : null;
    }
}
