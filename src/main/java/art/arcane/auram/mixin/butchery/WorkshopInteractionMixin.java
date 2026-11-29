package art.arcane.auram.mixin.butchery;

import art.arcane.auram.compat.adapt.GameplaySkillXp;
import art.arcane.auram.compat.butchery.ButcherWorkshop;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerPlayerGameMode.class)
abstract class WorkshopInteractionMixin {
    @WrapMethod(method = "useItemOn")
    private InteractionResult auram$observeWorkshop(ServerPlayer player, Level level, ItemStack stack,
                                                    InteractionHand hand, BlockHitResult hit, Operation<InteractionResult> original) {
        var pos = hit.getBlockPos();
        var before = level.getBlockState(pos);
        String path = ButcherWorkshop.blockPath(before);
        if (path.isEmpty() || !GameplaySkillXp.eligible(player)) return original.call(player, level, stack, hand, hit);

        var tool = stack.copy();
        var below = pos.below();
        var beforeBelow = level.getBlockState(below);
        boolean grate = path.equals("blood_grate");
        boolean carcass = ButcherWorkshop.carcass(path);
        boolean bleeding = carcass && ButcherWorkshop.bleeding(level, pos);
        int fluid = grate ? ButcherWorkshop.fluid(level, pos) : 0;
        InteractionResult result = original.call(player, level, stack, hand, hit);
        ButcherWorkshop.processed(player, before, level.getBlockState(pos), beforeBelow, level.getBlockState(below),
                tool, fluid, grate ? ButcherWorkshop.fluid(level, pos) : 0,
                carcass && !bleeding && ButcherWorkshop.bleeding(level, pos));
        return result;
    }
}
