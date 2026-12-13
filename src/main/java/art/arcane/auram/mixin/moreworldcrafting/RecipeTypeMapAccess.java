package art.arcane.auram.mixin.moreworldcrafting;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.Map;

@Mixin(RecipeManager.class)
public interface RecipeTypeMapAccess {
    @Invoker("byType")
    Map<ResourceLocation, Recipe<?>> auram$recipesOfType(RecipeType<?> type);
}
