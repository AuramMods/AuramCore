package art.arcane.auram.mixin.tectonic;

import art.arcane.auram.util.TectonicFluidPicker;
import com.bawnorton.mixinsquared.TargetHandler;
import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = NoiseBasedChunkGenerator.class, priority = 1500)
abstract class FluidPickerMixin {
    @TargetHandler(mixin = "dev.worldgen.tectonic.mixin.NoiseBasedChunkGeneratorMixin",
            name = "tectonic$fixLavaLevel")
    @Redirect(method = "@MixinSquared:Handler", remap = false, require = 0,
            at = @At(value = "INVOKE", target = "Lcom/google/common/base/Suppliers;"
                    + "memoize(Lcom/google/common/base/Supplier;)Lcom/google/common/base/Supplier;"))
    private Supplier<Aquifer.FluidPicker> auram$tagTectonicPicker(Supplier<Aquifer.FluidPicker> factory,
            BiomeSource source, Holder<NoiseGeneratorSettings> settings, CallbackInfo callback) {
        return Suppliers.memoize(() -> {
            Aquifer.FluidPicker picker = factory.get();
            return ModList.get().getModContainerById("tectonic")
                    .filter(mod -> mod.getModInfo().getVersion().toString().equals("3.0.17"))
                    .<Aquifer.FluidPicker>map(mod -> new TectonicFluidPicker(picker, settings.value().seaLevel()))
                    .orElse(picker);
        });
    }
}
