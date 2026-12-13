package art.arcane.auram.mixin.horizon;

import art.arcane.auram.client.horizon.ImpostorViewPick;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "fr.clixmods.livinghorizon.render.impostor.ImpostorRenderer$PageBatch", remap = false)
abstract class PageBatchMixin {
    @WrapMethod(method = "draw")
    private void auram$scopeViewPick(PoseStack.Pose pose, VertexConsumer vertices, Operation<Void> draw) {
        try (ImpostorViewPick ignored = ImpostorViewPick.beginDraw()) {
            draw.call(pose, vertices);
        }
    }
}
