package art.arcane.auram.mixin.minecraft;

import net.minecraft.core.IdMap;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.util.ZeroBitStorage;
import net.minecraft.world.level.chunk.HashMapPalette;
import net.minecraft.world.level.chunk.PaletteResize;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import net.minecraft.world.level.chunk.SingleValuePalette;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Optional;
import java.util.function.IntUnaryOperator;
import java.util.stream.LongStream;

@Mixin(PalettedContainer.class)
abstract class PalettedContainerPackMixin<T> {
    @Shadow private volatile PalettedContainer.Data<T> data;
    @Shadow @Final private PaletteResize<T> dummyPaletteResize;
    @Shadow public abstract void acquire();
    @Shadow public abstract void release();
    @Shadow private static <T> void swapPalette(int[] indices, IntUnaryOperator remap) { throw new AssertionError(); }

    /**
     * @author Auram
     * @reason Serialize a stock single-value section without unpacking thousands of zero indices.
     */
    @Overwrite
    public PalettedContainerRO.PackedData<T> pack(IdMap<T> registry, PalettedContainer.Strategy strategy) {
        acquire();
        try {
            var snapshot = data;
            if ((strategy == PalettedContainer.Strategy.SECTION_STATES || strategy == PalettedContainer.Strategy.SECTION_BIOMES)
                    && snapshot.storage().getClass() == ZeroBitStorage.class
                    && snapshot.storage().getSize() == strategy.size()
                    && snapshot.palette().getClass() == SingleValuePalette.class
                    && strategy.calculateBitsForSerialization(registry, 1) == 0) {
                var entries = new ArrayList<T>(1);
                entries.add(snapshot.palette().valueFor(0));
                return new PalettedContainerRO.PackedData<>(entries, Optional.empty());
            }

            HashMapPalette<T> packed = new HashMapPalette<>(registry, data.storage().getBits(), dummyPaletteResize);
            int size = strategy.size();
            int[] indices = new int[size];
            data.storage().unpack(indices);
            swapPalette(indices, index -> packed.idFor(data.palette().valueFor(index)));
            int width = strategy.calculateBitsForSerialization(registry, packed.getSize());
            Optional<LongStream> words = width == 0 ? Optional.empty()
                    : Optional.of(Arrays.stream(new SimpleBitStorage(width, size, indices).getRaw()));
            return new PalettedContainerRO.PackedData<>(packed.getEntries(), words);
        } finally {
            release();
        }
    }
}
