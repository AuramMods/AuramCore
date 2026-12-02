package art.arcane.auram.mixin.menu;

import art.arcane.auram.Auram;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(SimpleTexture.class)
abstract class BlackDirtTextureMixin {
    @Unique private static final ResourceLocation AURAM$DIRT =
            ResourceLocation.fromNamespaceAndPath("minecraft", "textures/gui/options_background.png");
    @Unique private static final ResourceLocation AURAM$BLACK =
            ResourceLocation.fromNamespaceAndPath(Auram.MODID, "textures/gui/solid_black.png");

    @ModifyArg(method = "getTextureImage", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/texture/SimpleTexture$TextureImage;load("
                    + "Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/resources/ResourceLocation;)"
                    + "Lnet/minecraft/client/renderer/texture/SimpleTexture$TextureImage;"), index = 1)
    private ResourceLocation auram$blackForDirectTextureDraws(ResourceLocation original) {
        // Mod option lists can bind the dirt texture directly, outside of GuiGraphics.
        return AURAM$DIRT.equals(original) ? AURAM$BLACK : original;
    }
}
