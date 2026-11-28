package art.arcane.auram.mixin.thaumaturge;

import art.arcane.auram.compat.thaumcraft.PrimalConservation;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.SpellSummary;
import com.leclowndu93150.thaumaturge.api.wands.WandAccess;
import com.leclowndu93150.thaumaturge.content.spell.casting.SpellCasting;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = SpellCasting.class, remap = false)
abstract class AdaptWandCastMixin {
    @WrapMethod(method = "cast")
    private static boolean auram$refundUtilityCast(Player player, ItemStack wand, ItemStack focus,
            Spell spell, SpellSummary summary, float power, float visShare, Operation<Boolean> original) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return original.call(player, wand, focus, spell, summary, power, visShare);
        }
        int rank = PrimalConservation.eligibleRank(serverPlayer, wand, spell);
        if (rank == 0) return original.call(player, wand, focus, spell, summary, power, visShare);
        var before = WandAccess.getAllVis(wand);
        boolean cast = original.call(player, wand, focus, spell, summary, power, visShare);
        if (cast && !wand.isEmpty()) PrimalConservation.refund(serverPlayer, wand, before, rank);
        return cast;
    }
}
