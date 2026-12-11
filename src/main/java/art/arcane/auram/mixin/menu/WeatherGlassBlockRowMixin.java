package art.arcane.auram.mixin.menu;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.duffopuffo.weatherglass.GlassBlocksScreen$BlockRow", remap = false)
abstract class WeatherGlassBlockRowMixin {
    @Unique private static final ResourceLocation auram$glass = ResourceLocation.withDefaultNamespace("block/glass");
    @Unique private ResourceLocation auram$previewTexture;

    @WrapOperation(method = {"render", "m_6311_"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;renderItem(Lnet/minecraft/world/item/ItemStack;II)V",
            remap = true), require = 1)
    private void auram$renderBlockPreview(GuiGraphics graphics, ItemStack icon, int x, int y, Operation<Void> original) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && minecraft.player != null) {
            original.call(graphics, icon, x, y);
            return;
        }
        if (icon.isEmpty()) return;

        // Even a plain baked item can call a biome or season tint handler that assumes a player exists.
        if (auram$previewTexture == null) {
            auram$previewTexture = BuiltInRegistries.ITEM.getKey(icon.getItem()).withPrefix("block/");
        }
        TextureAtlas atlas = minecraft.getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite sprite = atlas.getSprite(auram$previewTexture);
        if (sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation())) {
            sprite = atlas.getSprite(auram$glass);
        }
        graphics.blit(x, y, 0, 16, 16, sprite, 1F, 1F, 1F, 1F);
    }
}
