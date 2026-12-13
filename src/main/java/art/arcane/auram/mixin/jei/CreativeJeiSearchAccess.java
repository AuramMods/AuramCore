package art.arcane.auram.mixin.jei;

import mezz.jei.gui.input.GuiTextFieldFilter;
import mezz.jei.gui.overlay.IngredientListOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(value = IngredientListOverlay.class, remap = false)
public interface CreativeJeiSearchAccess {
    @Accessor("searchField") GuiTextFieldFilter auram$searchField();
}
