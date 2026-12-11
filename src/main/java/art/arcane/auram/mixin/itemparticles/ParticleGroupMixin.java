package art.arcane.auram.mixin.itemparticles;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import net.lopymine.itp.family.cache.FamilyParticlesAtlasCacheManager;
import net.lopymine.itp.family.cache.FamilyParticlesSpawnAreasCacheManager;
import net.lopymine.itp.resourcepack.manager.ParticlesConfigsManager;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

@Pseudo
@Mixin(targets = "net.lopymine.itp.resourcepack.manager.ParticlesConfigsManager", remap = false)
abstract class ParticleGroupMixin {
    @Shadow @Final private static AtomicInteger VERSION;
    @Unique private static final ThreadLocal<String> auram$generatedNamespace = new ThreadLocal<>();

    @Inject(method = "getParticleTexturesData", at = @At(value = "INVOKE", target =
            "Lnet/lopymine/itp/family/FamilyParticleData;generateFamilyTextures(Lnet/lopymine/itp/utils/iac/RenderedItemImage;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/world/item/Item;)Lnet/lopymine/itp/family/FamilyParticleData$GeneratedTextures;"))
    private static void auram$markGenerated(CallbackInfoReturnable<?> cir, @Local(argsOnly = true) ResourceLocation itemId) {
        auram$generatedNamespace.set(itemId.getNamespace());
    }

    @WrapMethod(method = "linkGroup")
    private static boolean auram$checkpointGroup(List<?> entries, ParticlesConfigsManager.ReloadData data,
                                                 ParticlesConfigsManager.ReloadInfo info, boolean debug, Operation<Boolean> link) {
        try {
            boolean complete = link.call(entries, data, info, debug);
            String namespace = auram$generatedNamespace.get();
            if (complete && namespace != null && data.getVersion() == VERSION.get()) {
                FamilyParticlesSpawnAreasCacheManager.save(namespace);
                FamilyParticlesAtlasCacheManager.save(namespace);
            }
            return complete;
        } finally {
            auram$generatedNamespace.remove();
        }
    }
}
