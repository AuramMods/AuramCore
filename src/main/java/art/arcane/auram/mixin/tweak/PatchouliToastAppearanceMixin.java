package art.arcane.auram.mixin.tweak;

import art.arcane.auram.client.ToastAppearance;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import vazkii.patchouli.client.base.ClientAdvancements;

@Pseudo
@Mixin(ClientAdvancements.LexiconToast.class)
abstract class PatchouliToastAppearanceMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V"))
    private void auram$drawDarkBackground(GuiGraphics graphics, ResourceLocation texture,
                                          int x, int y, int u, int v, int width, int height, Operation<Void> original) {
        ToastAppearance.drawBackground(graphics, x, y, width, height);
    }

    @ModifyConstant(method = "render", constant = @Constant(intValue = 0xFF500050))
    private int auram$brightBookTitle(int color) {
        return ToastAppearance.BOOK_TITLE;
    }

    @ModifyConstant(method = "render", constant = @Constant(intValue = 0xFF000000))
    private int auram$brightBookDetail(int color) {
        return ToastAppearance.DETAIL_TEXT;
    }
}
