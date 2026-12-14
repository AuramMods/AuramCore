package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.client.BaseResourcePacks;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.PackResources;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.io.File;
import java.util.List;

@Mixin(value = Minecraft.class, priority = 1100)
abstract class BaseResourcePacksMixin {
    @Shadow @Final public File gameDirectory;

    @ModifyExpressionValue(method = {"<init>", "reloadResourcePacks(Z)Ljava/util/concurrent/CompletableFuture;"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/repository/PackRepository;openAllSelected()Ljava/util/List;"),
            require = 2)
    private List<PackResources> auram$addBasePacks(List<PackResources> selected) {
        return BaseResourcePacks.insert(gameDirectory.toPath(), selected);
    }
}
