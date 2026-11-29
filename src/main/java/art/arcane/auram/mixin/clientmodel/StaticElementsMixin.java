package art.arcane.auram.mixin.clientmodel;

import art.arcane.auram.client.model.StaticFaceCache;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.model.ElementsModel;
import net.minecraftforge.client.model.IModelBuilder;
import net.minecraftforge.client.model.geometry.IGeometryBakingContext;
import org.spongepowered.asm.mixin.Mixin;

import java.util.function.Function;

@Mixin(value = ElementsModel.class, remap = false)
abstract class StaticElementsMixin {
    @WrapMethod(method = "addQuads")
    private void auram$staticElements(IGeometryBakingContext context, IModelBuilder<?> builder, ModelBaker baker,
                                      Function<Material, TextureAtlasSprite> sprites, ModelState state,
                                      ResourceLocation location, Operation<Void> original) {
        if (!StaticFaceCache.ENABLED || ((Object) this).getClass() != ElementsModel.class) {
            original.call(context, builder, baker, sprites, state, location);
            return;
        }
        boolean nested = StaticFaceCache.enterElements();
        try {
            original.call(context, builder, baker, sprites, state, location);
        } finally {
            StaticFaceCache.exitElements(nested);
        }
    }
}
