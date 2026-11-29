package art.arcane.auram.mixin.trinkster;

import art.arcane.auram.compat.adapt.GameplaySkillXp;
import art.arcane.auram.compat.trinkster.TrinksterAdaptations;
import art.arcane.auram.compat.trinkster.TrinksterProgress;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mcjty.fancytrinkets.modules.loot.EssenceLootModifier;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = EssenceLootModifier.class, remap = false)
abstract class EssenceLootMixin {
    @Shadow @Final private ResourceLocation item;

    @ModifyExpressionValue(method = "doApply", at = @At(value = "FIELD",
            target = "Lcom/mcjty/fancytrinkets/modules/loot/EssenceLootModifier;chance:F"))
    private float auram$essenceChance(float chance, @Local(argsOnly = true) LootContext context) {
        if (chance <= 0f || chance >= 1f || !TrinksterProgress.MOD.equals(item.getNamespace())
                || !item.getPath().endsWith("_essence")) return chance;
        var player = auram$creditedPlayer(context);
        int percent = TrinksterAdaptations.benefit(player, TrinksterAdaptations.Perk.ESSENCE);
        return percent > 0 ? Math.min(1f, chance * (percent / 100f)) : chance;
    }

    @WrapMethod(method = "doApply")
    private ObjectArrayList<ItemStack> auram$actualDrop(ObjectArrayList<ItemStack> loot, LootContext context,
                                                      Operation<ObjectArrayList<ItemStack>> original) {
        int oldSize = loot.size();
        var result = original.call(loot, context);
        var player = auram$creditedPlayer(context);
        if (!GameplaySkillXp.eligible(player)) return result;
        for (int index = oldSize; index < result.size(); index++) {
            var id = BuiltInRegistries.ITEM.getKey(result.get(index).getItem());
            if (TrinksterProgress.MOD.equals(id.getNamespace()) && id.getPath().endsWith("_essence")) {
                TrinksterProgress.work(player, "loot/essence", 10, "essence", 1, 22);
                break;
            }
        }
        return result;
    }

    private static ServerPlayer auram$creditedPlayer(LootContext context) {
        return context.getParamOrNull(LootContextParams.KILLER_ENTITY) instanceof ServerPlayer player
                && context.getParamOrNull(LootContextParams.LAST_DAMAGE_PLAYER) == player ? player : null;
    }
}
