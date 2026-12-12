package art.arcane.auram.mixin.butcheryhud;

import art.arcane.auram.client.butchery.HudHintRay;
import net.minecraftforge.client.event.RenderGuiEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = RenderGuiEvent.Pre.class, remap = false)
abstract class HintEventMixin implements HudHintRay.Owner {
    @Unique private HudHintRay auram$ray;

    @Override
    public HudHintRay auram$hintRay() {
        if (auram$ray == null) auram$ray = new HudHintRay();
        return auram$ray;
    }
}
