package art.arcane.auram.mixin.astral;

import art.arcane.auram.compat.astral.AstralAdaptations;
import hellfirepvp.astralsorcery.common.item.tool.CrystalToolItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Consumer;

@Mixin(ItemStack.class)
public abstract class CrystalWearMixin {
    @ModifyVariable(method = "hurtAndBreak", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int auram$preserveFacets(int damage, int ignoredAmount, LivingEntity holder, Consumer<?> onBreak) {
        var stack = (ItemStack) (Object) this;
        if (holder instanceof ServerPlayer player && stack.getItem() instanceof CrystalToolItem) {
            return AstralAdaptations.crystalWear(player, damage);
        }
        return damage;
    }
}
