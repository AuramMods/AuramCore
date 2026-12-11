package art.arcane.auram.mixin.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "com.duffopuffo.weatherglass.GlassBlocksScreen$BlockRow", remap = false)
abstract class WeatherGlassBlockRowMixin {
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;<init>(Lnet/minecraft/world/level/ItemLike;)V"), index = 0, require = 1)
    private ItemLike auram$worldlessPreview(ItemLike item) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null) {
            return item;
        }

        // Inspect the baked model without resolving item overrides or invoking a renderer that may need a level.
        BakedModel model = minecraft.getItemRenderer().getItemModelShaper().getItemModel(item.asItem());
        if (model != null && (model.isCustomRenderer() || model.getOverrides() != ItemOverrides.EMPTY)) {
            return Items.GLASS;
        }
        return item;
    }
}
