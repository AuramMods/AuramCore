package art.arcane.auram.mixin.naturist;

import art.arcane.auram.compat.naturesaura.NaturistAdaptations;
import art.arcane.auram.compat.naturesaura.NaturistProgress;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.ellpeck.naturesaura.api.aura.container.BasicAuraContainer;
import de.ellpeck.naturesaura.api.aura.container.IAuraContainer;
import de.ellpeck.naturesaura.blocks.tiles.BlockEntityNatureAltar;
import de.ellpeck.naturesaura.recipes.AltarRecipe;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockEntityNatureAltar.class)
abstract class NaturalAltarMixin {
    @Shadow(remap = false) private AltarRecipe currentRecipe;

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;ceil(D)I"))
    private int auram$infusionDebit(int before) {
        return NaturistAdaptations.cost((BlockEntityNatureAltar) (Object) this, NaturistAdaptations.Perk.INFUSION, before);
    }

    @WrapOperation(method = "tick", remap = false, at = @At(value = "INVOKE", ordinal = 0, remap = false,
            target = "Lde/ellpeck/naturesaura/api/aura/container/BasicAuraContainer;drainAura(IZ)I"))
    private int auram$cacheRate(BasicAuraContainer source, int amount, boolean simulate, Operation<Integer> original) {
        var altar = (BlockEntityNatureAltar) (Object) this;
        int improved = NaturistAdaptations.benefit(NaturistProgress.owner(altar), NaturistAdaptations.Perk.CACHE);
        return original.call(source, Math.max(improved, amount), simulate);
    }

    @WrapOperation(method = "tick", remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lde/ellpeck/naturesaura/api/aura/container/IAuraContainer;storeAura(IZ)I"))
    private int auram$stored(IAuraContainer receiver, int amount, boolean simulate, Operation<Integer> original) {
        int received = original.call(receiver, amount, simulate);
        if (!simulate && received > 0)
            NaturistProgress.work(NaturistProgress.owner((BlockEntityNatureAltar) (Object) this),
                    "storage/charged", 11, "cache", 1, 10);
        return received;
    }

    @WrapOperation(method = "tick", remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraftforge/items/ItemStackHandler;setStackInSlot(ILnet/minecraft/world/item/ItemStack;)V"))
    private void auram$infused(ItemStackHandler items, int slot, ItemStack output, Operation<Void> original) {
        original.call(items, slot, output);
        var altar = (BlockEntityNatureAltar) (Object) this;
        NaturistProgress.infusion(altar, currentRecipe, output);
    }
}
