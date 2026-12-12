package art.arcane.auram.util;

import art.arcane.auram.Auram;
import java.util.function.Function;
import java.util.function.IntBinaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.InterModProcessEvent;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

@Mod.EventBusSubscriber(modid = Auram.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class WellFlatness {
    private static Function<ChunkGenerator, IntBinaryOperator> planetFloor = generator -> null;

    @SubscribeEvent
    @SuppressWarnings("unchecked")
    public static void connect(InterModProcessEvent event) {
        event.getIMCStream("cubism_noise_column_floor_v1"::equals)
                .filter(message -> "cubism".equals(message.senderModId()))
                .forEach(message -> planetFloor = (Function<ChunkGenerator, IntBinaryOperator>) message.messageSupplier().get());
    }

    private WellFlatness() { }

    @FunctionalInterface
    public interface ColumnTest {
        boolean matches(int dx, int dz);
    }

    public static boolean test(Structure.GenerationContext context, BlockPos center, int radius) {
        if(context.chunkGenerator().getClass()==NoiseBasedChunkGenerator.class) {
            try(TerrainBatch batch=new TerrainBatch((NoiseBasedChunkGenerator)context.chunkGenerator(),
                    context.heightAccessor(),context.randomState(),false)) {
                return scan(radius,(dx,dz)->{
                    int x=center.getX()+dx,z=center.getZ()+dz;
                    int floorY = center.getY() + 1;
                    return batch.state(x, center.getY(), z, floorY).isAir()
                            && !batch.state(x, floorY, z, floorY).isAir();
                });
            }
        }
        IntBinaryOperator floor = planetFloor.apply(context.chunkGenerator());
        if (floor != null && context.chunkGenerator() instanceof NoiseBasedChunkGenerator noise) {
            int y = center.getY();
            try (TerrainBatch batch = new TerrainBatch(noise, context.heightAccessor(), context.randomState(), false)) {
                return scan(radius, (dx, dz) -> {
                    int x = center.getX() + dx, z = center.getZ() + dz;
                    int lowest = floor.applyAsInt(x, z);
                    if (y + 1 < lowest) return false;
                    // The planet's column is the noise column with every cell below the wedge cut away.
                    var cell = batch.borrowCell(x, z, y, y + 1);
                    if (cell != null) return (y < lowest || cell.state(x, y, z).isAir())
                            && !cell.state(x, y + 1, z).isAir();
                    var column = noise.getBaseColumn(x, z, context.heightAccessor(), context.randomState());
                    return column.getBlock(y).isAir() && !column.getBlock(y + 1).isAir();
                });
            }
        }
        return scan(radius, (dx, dz) -> {
            NoiseColumn column = context.chunkGenerator().getBaseColumn(center.getX() + dx, center.getZ() + dz,
                    context.heightAccessor(), context.randomState());
            return column.getBlock(center.getY()).isAir() && !column.getBlock(center.getY() + 1).isAir();
        });
    }

    /** Exact Malum predicate for radii whose square scan fits an int. */
    public static boolean scan(int radius, ColumnTest column) {
        int required = radius * radius * 2;
        // The original loops are empty for zero/negative radii; preserve even its
        // integer-overflow behavior for the final threshold in that case.
        if (radius <= 0) return 0 >= required;
        int remaining = radius * radius * 4;
        int matches = 0;
        for (int dx = -radius; dx < radius; dx++) {
            for (int dz = -radius; dz < radius; dz++) {
                if (column.matches(dx, dz)) matches++;
                remaining--;
                if (matches >= required) return true;
                if (matches + remaining < required) return false;
            }
        }
        return matches >= required;
    }
}
