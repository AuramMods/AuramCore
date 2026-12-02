package art.arcane.auram.mixin.controls;

import net.minecraft.client.gui.components.AbstractSliderButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractSliderButton.class)
public interface SliderValueAccess {
    @Accessor("value")
    double auram$position();
}
