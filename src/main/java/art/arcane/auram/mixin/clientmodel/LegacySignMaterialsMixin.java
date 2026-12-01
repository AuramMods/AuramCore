package art.arcane.auram.mixin.clientmodel;

import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.WoodType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Sheets.class)
abstract class LegacySignMaterialsMixin {
    @Inject(method = "getSignMaterial", at = @At("RETURN"), cancellable = true)
    private static void auram$legacySign(WoodType wood, CallbackInfoReturnable<Material> result) {
        if (result.getReturnValue() != null) return;
        String texture = switch (wood.name()) {
            case "atum_palm", "atum_deadwood", "echo", "bloom" -> wood.name();
            default -> null;
        };
        if (texture != null) {
            result.setReturnValue(new Material(Sheets.SIGN_SHEET, new ResourceLocation("entity/signs/" + texture)));
        }
    }

    @Inject(method = "getHangingSignMaterial", at = @At("RETURN"), cancellable = true)
    private static void auram$legacyHangingSign(WoodType wood, CallbackInfoReturnable<Material> result) {
        if (result.getReturnValue() != null) return;
        String texture = switch (wood.name()) {
            case "echo", "bloom" -> wood.name();
            default -> null;
        };
        if (texture != null) {
            result.setReturnValue(new Material(Sheets.SIGN_SHEET, new ResourceLocation("entity/signs/hanging/" + texture)));
        }
    }
}
