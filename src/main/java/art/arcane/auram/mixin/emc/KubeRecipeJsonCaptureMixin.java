package art.arcane.auram.mixin.emc;

import art.arcane.auram.emc.capture.RecipeJsonStore;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;

@Pseudo
@Mixin(targets = "dev.latvian.mods.kubejs.recipe.RecipesEventJS", remap = false)
abstract class KubeRecipeJsonCaptureMixin {
    private static volatile Field auram$json;

    @Inject(method = "createRecipe", at = @At("RETURN"))
    private void auram$captureScriptedJson(@Coerce Object recipeJs, CallbackInfoReturnable<Recipe<?>> cir) {
        Recipe<?> recipe = cir.getReturnValue();
        if (recipe == null || recipeJs == null) return;
        try {
            Field field = auram$json;
            if (field == null) auram$json = field = recipeJs.getClass().getField("json");
            Object json = field.get(recipeJs);
            if (json instanceof JsonObject object) {
                ResourceLocation id = recipe.getId();
                RecipeJsonStore.recordScripted(id, object);
            }
        } catch (ReflectiveOperationException ignored) {
            // KubeJS changed shape; datapack JSON remains available for this id.
        }
    }
}
