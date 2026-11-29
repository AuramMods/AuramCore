package art.arcane.auram.mixin.trinkster;

import com.mcjty.fancytrinkets.modules.xpcrafter.blocks.ExperienceCrafterBE;
import com.mcjty.fancytrinkets.modules.xpcrafter.recipe.XpRecipe;
import mcjty.lib.container.GenericItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.Optional;

@Mixin(value = ExperienceCrafterBE.class, remap = false)
public interface ExperienceCrafterAccess {
    @Accessor("items") GenericItemHandler auram$items();
    @Accessor("experience") void auram$experience(int amount);
    @Invoker("findRecipe") Optional<XpRecipe> auram$recipe();
}
