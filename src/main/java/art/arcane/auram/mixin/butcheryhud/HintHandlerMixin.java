package art.arcane.auram.mixin.butcheryhud;

import art.arcane.auram.client.butchery.HudHintRay;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraftforge.client.event.RenderGuiEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = {
        "net.mcreator.butchery.client.screens.SkinninghintOverlay",
        "net.mcreator.butchery.client.screens.CleaverhintOverlay",
        "net.mcreator.butchery.client.screens.HacksawhintOverlay",
        "net.mcreator.butchery.client.screens.HammerhintOverlay",
        "net.mcreator.butchery.client.screens.SalthintOverlay",
        "net.mcreator.butchery.client.screens.WaterbottlehintOverlay",
        "net.mcreator.butchery.client.screens.SkinhintOverlay",
        "net.mcreator.butchery.client.screens.RagskinrackhintOverlay"
}, remap = false)
abstract class HintHandlerMixin {
    @WrapMethod(method = "eventHandler")
    private static void auram$scopeHintRay(RenderGuiEvent.Pre event, Operation<Void> handler) {
        HudHintRay.render(event, handler);
    }
}
