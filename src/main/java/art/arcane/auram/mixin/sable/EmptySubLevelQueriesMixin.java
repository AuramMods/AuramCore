package art.arcane.auram.mixin.sable;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import dev.ryanhcode.sable.ActiveSableCompanion;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.ClientSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.Position;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.LogicalSidedProvider;
import net.minecraftforge.fml.LogicalSide;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.util.SubLevelInclusiveLevelEntityGetter", remap = false)
abstract class EmptySubLevelQueriesMixin {
    private static final String UNTYPED = "m_142232_(Lnet/minecraft/world/phys/AABB;Ljava/util/function/Consumer;)V";
    private static final String TYPED = "m_142137_(Lnet/minecraft/world/level/entity/EntityTypeTest;Lnet/minecraft/world/phys/AABB;Lnet/minecraft/util/AbortableIterationConsumer;)V";

    @Shadow @Final private Level level;

    // This center feeds only the containing-plot lookup, after Sable's oversized-box check.
    @Redirect(method = {UNTYPED, TYPED}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/phys/AABB;m_82399_()Lnet/minecraft/world/phys/Vec3;"), require = 2)
    private Vec3 auram$queryCenter(AABB box, @Share("emptyAtStart") LocalBooleanRef emptyAtStart) {
        boolean empty = auram$knownEmpty();
        emptyAtStart.set(empty);
        return empty ? null : box.getCenter();
    }

    @Redirect(method = {UNTYPED, TYPED}, at = @At(value = "INVOKE", target =
            "Ldev/ryanhcode/sable/ActiveSableCompanion;getContaining(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/Position;)Ldev/ryanhcode/sable/sublevel/SubLevel;"), require = 2)
    private SubLevel auram$containingPlot(ActiveSableCompanion companion, Level world, Position center) {
        return center == null ? null : companion.getContaining(world, center);
    }

    @Inject(method = {UNTYPED, TYPED}, at = @At(value = "NEW", ordinal = 0,
            target = "dev/ryanhcode/sable/companion/math/BoundingBox3d"), cancellable = true, require = 2)
    private void auram$afterDelegate(CallbackInfo ci, @Share("emptyAtStart") LocalBooleanRef emptyAtStart) {
        // The callback may have installed the first plot, or made a nested query of its own.
        if (emptyAtStart.get() && auram$knownEmpty()) ci.cancel();
    }

    @Unique
    private boolean auram$knownEmpty() {
        if (Sable.HELPER == null || Sable.HELPER.getClass() != ActiveSableCompanion.class) return false;
        if (level.isClientSide()) {
            if (!LogicalSidedProvider.WORKQUEUE.get(LogicalSide.CLIENT).isSameThread()) return false;
            SubLevelContainer plots = SubLevelContainer.getContainer(level);
            return plots != null && plots.getClass() == ClientSubLevelContainer.class && plots.getLoadedCount() == 0;
        }
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()) return false;
        SubLevelContainer plots = SubLevelContainer.getContainer(level);
        return plots != null && plots.getClass() == ServerSubLevelContainer.class && plots.getLoadedCount() == 0;
    }
}
