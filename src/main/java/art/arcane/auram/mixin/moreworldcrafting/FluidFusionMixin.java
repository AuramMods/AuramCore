package art.arcane.auram.mixin.moreworldcrafting;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Pseudo
@Mixin(targets = "com.xiaoyu.more_world_crafting.crafting.FluidFusionManager", remap = false)
abstract class FluidFusionMixin {
    @Shadow @Final private static Map<?, ?> activeFusions;
    @Shadow @Final private static Map<?, ?> customRecipes;
    @Unique private static final ResourceLocation auram$fusionId = new ResourceLocation("more_world_crafting", "fluid_fusion");

    @Inject(method = "tick", at = @At(value = "INVOKE", target =
            "Lcom/xiaoyu/more_world_crafting/crafting/FluidFusionManager;getFluidItems(Lnet/minecraft/world/level/Level;)Ljava/util/List;"),
            cancellable = true, require = 1)
    private static void auram$skipEmptyFusionSearch(Level level, CallbackInfo ci) {
        if (!activeFusions.isEmpty() || !customRecipes.isEmpty()) return;
        RecipeType<?> type = ForgeRegistries.RECIPE_TYPES.getValue(auram$fusionId);
        RecipeTypeMapAccess manager = (RecipeTypeMapAccess) level.getRecipeManager();
        if (type != null && manager.auram$recipesOfType(type).isEmpty()) ci.cancel();
    }
}
