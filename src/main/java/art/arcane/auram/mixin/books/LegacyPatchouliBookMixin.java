package art.arcane.auram.mixin.books;

import com.google.gson.JsonObject;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vazkii.patchouli.common.book.Book;
import vazkii.patchouli.common.book.BookRegistry;
import vazkii.patchouli.xplat.XplatModContainer;

import java.io.InputStream;

@Mixin(value = BookRegistry.class, remap = false)
abstract class LegacyPatchouliBookMixin {
    @WrapOperation(method = "loadBook", at = @At(value = "NEW",
            target = "(Lcom/google/gson/JsonObject;Lvazkii/patchouli/xplat/XplatModContainer;Lnet/minecraft/resources/ResourceLocation;Z)Lvazkii/patchouli/common/book/Book;"))
    private Book auram$migrateExtraAlchemy(JsonObject json, XplatModContainer mod, ResourceLocation id,
                                          boolean external, Operation<Book> original) {
        if (!external && id.getNamespace().equals("extraalchemy") && id.getPath().equals("alchemist_guide")
                && !json.has("use_resource_pack")) {
            json.addProperty("use_resource_pack", true);
        }
        return original.call(json, mod, id, external);
    }

    @Inject(method = "loadBook", at = @At("HEAD"), cancellable = true)
    private void auram$skipEmptyExtension(XplatModContainer mod, ResourceLocation id, InputStream data,
                                         boolean external, CallbackInfo callback) {
        if (external || !id.getNamespace().equals("ars_controle") || !id.getPath().equals("ars_controle")) return;
        var modFile = net.minecraftforge.fml.ModList.get().getModFileById("ars_controle");
        if (modFile != null && modFile.getMods().stream().anyMatch(info ->
                info.getModId().equals("ars_controle") && info.getVersion().toString().equals("1.1.1"))) {
            // This release ships only an obsolete extension declaration for the Ars Nouveau notebook.
            callback.cancel();
        }
    }
}
