package art.arcane.auram.mixin.jei;

import appeng.api.features.P2PTunnelAttunementInternal;
import appeng.core.localization.ItemModText;
import appeng.integration.modules.jei.AttunementCategory;
import appeng.integration.modules.jei.AttunementDisplay;
import appeng.integration.modules.jei.JEIPlugin;
import art.arcane.auram.client.jei.JeiStartWork;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

import java.util.ArrayList;

@Pseudo
@Mixin(value = JEIPlugin.class, remap = false)
abstract class DeferredAe2AttunementMixin {
    @WrapMethod(method = "registerP2PAttunement")
    private void auram$scanTunnelsAcrossFrames(IRecipeRegistration registration, Operation<Void> original) {
        if (!JeiStartWork.isBatchingRecipeRegistration()) {
            original.call(registration);
            return;
        }
        var display = new ArrayList<AttunementDisplay>();
        for (var resultant : P2PTunnelAttunementInternal.getApiTunnels()) {
            var found = new ArrayList<ItemStack>();
            JeiStartWork.forEach(BuiltInRegistries.ITEM.iterator(), item -> {
                ItemStack stack = new ItemStack(item);
                if (resultant.stackPredicate().test(stack)) found.add(stack);
            });
            JeiStartWork.later(() -> {
                Ingredient input = Ingredient.of(found.stream());
                if (!input.isEmpty()) {
                    display.add(new AttunementDisplay(input, resultant.tunnelType(),
                            ItemModText.P2P_API_ATTUNEMENT.text(), resultant.description()));
                }
            });
        }
        JeiStartWork.forEach(P2PTunnelAttunementInternal.getTagTunnels().entrySet().iterator(), tag -> {
            Ingredient input = Ingredient.of(tag.getKey());
            if (!input.isEmpty()) {
                display.add(new AttunementDisplay(input, tag.getValue(), ItemModText.P2P_TAG_ATTUNEMENT.text()));
            }
        });
        JeiStartWork.enqueueBatchedRecipeRegistration(() -> registration.addRecipes(AttunementCategory.TYPE, display));
    }
}
