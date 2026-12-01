package art.arcane.auram.mixin.clientmodel;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.sources.DirectoryLister;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Predicate;

@Mixin(DirectoryLister.class)
abstract class MidnightSignSpriteMixin {
    @Shadow @Final private String sourcePath;
    @Shadow @Final private String idPrefix;

    @ModifyVariable(method = "run", at = @At("HEAD"), argsOnly = true)
    private SpriteSource.Output auram$aliasMisspelledSign(SpriteSource.Output output,
                                                        @Local(argsOnly = true) ResourceManager resources) {
        if (!sourcePath.equals("block_entity/sign") || !idPrefix.equals("entity/signs/")
                || resources.getResource(new ResourceLocation("midnight", "textures/block_entity/sign/dark_willow.png")).isPresent()) {
            return output;
        }
        return new SpriteSource.Output() {
            @Override
            public void add(ResourceLocation sprite, Resource resource) {
                output.add(sprite, resource);
                if (sprite.getNamespace().equals("midnight") && sprite.getPath().equals("entity/signs/dark_wilow")) {
                    output.add(sprite.withPath("entity/signs/dark_willow"), resource);
                }
            }

            @Override
            public void add(ResourceLocation sprite, SpriteSource.SpriteSupplier supplier) {
                output.add(sprite, supplier);
            }

            @Override
            public void removeAll(Predicate<ResourceLocation> matches) {
                output.removeAll(matches);
            }
        };
    }
}
