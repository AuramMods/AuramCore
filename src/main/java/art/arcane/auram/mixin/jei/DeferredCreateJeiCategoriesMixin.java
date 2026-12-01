package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.JeiStartWork;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.function.Consumer;

@Pseudo
@Mixin(targets = "com.simibubi.create.compat.jei.CreateJEI", remap = false)
abstract class DeferredCreateJeiCategoriesMixin {
    @WrapOperation(method = "registerRecipes", require = 0, at = @At(value = "INVOKE",
            target = "Ljava/util/List;forEach(Ljava/util/function/Consumer;)V"))
    private <T> void auram$generateEachCategoryOnItsOwnFrame(List<T> categories, Consumer<T> register,
                                                           Operation<Void> call) {
        if (!JeiStartWork.isBatchingRecipeRegistration()) {
            call.call(categories, register);
            return;
        }
        for (T category : categories) {
            JeiStartWork.enqueueBatchedRecipeRegistration(() -> register.accept(category));
        }
    }
}
