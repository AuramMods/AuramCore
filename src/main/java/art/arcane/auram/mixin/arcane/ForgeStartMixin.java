package art.arcane.auram.mixin.arcane;

import art.arcane.auram.compat.arcane.ArcaneRituals;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.stal111.forbidden_arcanus.common.block.HephaestusForgeBlock;
import com.stal111.forbidden_arcanus.common.block.entity.forge.HephaestusForgeBlockEntity;
import com.stal111.forbidden_arcanus.common.item.RitualStarterItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = HephaestusForgeBlock.class, remap = false)
abstract class ForgeStartMixin {
    @WrapOperation(method = "use", remap = true, at = @At(value = "INVOKE", remap = false,
            target = "Lcom/stal111/forbidden_arcanus/common/item/RitualStarterItem;tryStartRitual(Lcom/stal111/forbidden_arcanus/common/block/entity/forge/HephaestusForgeBlockEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;)V"))
    private void arcane$ritualStarted(RitualStarterItem starter, HephaestusForgeBlockEntity forge, Level level,
                                      ItemStack stack, Player player, Operation<Void> original) {
        var manager = forge.getRitualManager();
        int uses = starter.getRemainingUses(stack);
        int before = forge.getEssenceManager().getAureal();
        original.call(starter, forge, level, stack, player);
        if (manager.isRitualActive() && starter.getRemainingUses(stack) < uses) {
            ArcaneRituals.started(forge, player, before);
        }
    }
}
