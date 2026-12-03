package art.arcane.auram.smoke.mixin;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;

@Pseudo
@Mixin(targets = "terrablender.util.LevelUtils", remap = false)
public abstract class TerraBlenderRegionOrderSmokeMixin {
    @Inject(method = "initializeOnServerStart", at = @At("HEAD"), remap = false)
    private static void auramSmoke$stabilizeRegionIndices(CallbackInfo callback) throws ReflectiveOperationException {
        if (!Boolean.getBoolean("auram.smoke.orderTerraBlenderRegions")) return;
        Class<?> registry = Class.forName("terrablender.api.Regions");
        Field regionsField = registry.getDeclaredField("regions");
        Field indicesField = registry.getDeclaredField("indices");
        regionsField.setAccessible(true);
        indicesField.setAccessible(true);

        @SuppressWarnings("unchecked")
        var regions = (Map<?, LinkedHashMap<ResourceLocation, Object>>) regionsField.get(null);
        @SuppressWarnings("unchecked")
        var indices = (Map<?, Map<ResourceLocation, Integer>>) indicesField.get(null);
        var vanillaFirst = Comparator.<ResourceLocation, Boolean>comparing(id -> !id.getNamespace().equals("minecraft"))
                .thenComparing(Comparator.naturalOrder());
        for (var entry : regions.entrySet()) {
            var byName = entry.getValue();
            var indexByName = indices.get(entry.getKey());
            var sorted = byName.entrySet().stream().map(Map.Entry::copyOf)
                    .sorted(Map.Entry.comparingByKey(vanillaFirst)).toList();
            byName.clear();
            indexByName.clear();
            for (var region : sorted) {
                indexByName.put(region.getKey(), byName.size());
                byName.put(region.getKey(), region.getValue());
            }
            LogUtils.getLogger().info("Parity TerraBlender regions {}: {}", entry.getKey(), byName.keySet());
        }
    }
}
