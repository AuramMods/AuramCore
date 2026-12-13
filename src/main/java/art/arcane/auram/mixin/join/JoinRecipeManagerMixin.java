package art.arcane.auram.mixin.join;

import art.arcane.auram.join.BoundJoinRecipes;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.function.Consumer;

@Mixin(RecipeManager.class)
abstract class JoinRecipeManagerMixin {
    @WrapOperation(method = "replaceRecipes", at = @At(value = "INVOKE",
            target = "Ljava/lang/Iterable;forEach(Ljava/util/function/Consumer;)V"))
    private void auram$indexDelta(Iterable<Recipe<?>> input, Consumer<Recipe<?>> add, Operation<Void> original,
                                  @Local Map<RecipeType<?>, Map<ResourceLocation, Recipe<?>>> types,
                                  @Share("names") LocalRef<Map<ResourceLocation, Recipe<?>>> names) {
        if (input instanceof BoundJoinRecipes bound) names.set(bound.attach(types));
        else original.call(input, add);
    }

    @WrapOperation(method = "replaceRecipes", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
            target = "Lnet/minecraft/world/item/crafting/RecipeManager;byName:Ljava/util/Map;"))
    private void auram$attachGeneration(RecipeManager manager, Map<ResourceLocation, Recipe<?>> vanilla, Operation<Void> write,
                                        @Share("names") LocalRef<Map<ResourceLocation, Recipe<?>>> names) {
        write.call(manager, names.get() == null ? vanilla : names.get());
    }
}
