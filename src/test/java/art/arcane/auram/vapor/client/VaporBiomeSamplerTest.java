package art.arcane.auram.vapor.client;

import art.arcane.auram.field.VoxelGrid.Position;
import art.arcane.auramterrain.util.SurfaceBiomeSampler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class VaporBiomeSamplerTest {
    @Test
    public void volumeSamplesFollowLiveBiomeChangesAtMovingBoundaries() {
        VaporAtmosphere.updateBliss(unused -> null, unused -> false, null);
        try {
            for (long seed : new long[]{37L, -592517L}) verify(seed);
        } finally {
            VaporAtmosphere.clearBliss();
        }
    }

    private static void verify(long seed) {
        var control = new Source();
        var actual = new Source();
        var vanilla = new BiomeManager(control, seed);
        var sampler = SurfaceBiomeSampler.forVapor(seed, actual);
        var pos = new BlockPos.MutableBlockPos();
        var fog = VaporAtmosphere.current();
        var origins = new Position[]{new Position(-130, -12, 34), new Position(-128, -12, 34),
                new Position(-128, -10, 36), new Position(-128, -10, 36), new Position(830, -80, -760)};
        for (int i = 0; i < origins.length; i++) {
            int epoch = i;
            var weather = new VaporAtmosphere.Sample(.05f, .4f, i == 1 ? 0 : .5f, 0f, 0f);
            var snapshot = VaporErosionSnapshot.capture(fog, weather, origins[i],
                    section -> Math.floorMod(section.x() - section.y() + section.z() + epoch, 7) != 0,
                    (x, z) -> 35 + Math.floorMod(x - z, 64) + epoch * 3,
                    (x, y, z) -> {
                        pos.set(x, y, z);
                        vanilla.getBiome(pos);
                        sampler.apply(pos);
                        assertEquals(control.last, actual.last);
                        return ((actual.last + epoch) & 1) == 0;
                    });
            assertNotNull(snapshot.resolve());
            assertEquals(control.reads, actual.reads);
        }
        assertTrue(control.reads > 35_937);
    }

    private static final class Source implements BiomeManager.NoiseBiomeSource {
        long last;
        int reads;
        @Override public Holder<Biome> getNoiseBiome(int x, int y, int z) {
            last = BlockPos.asLong(x, y, z);
            reads++;
            return null;
        }
    }
}
