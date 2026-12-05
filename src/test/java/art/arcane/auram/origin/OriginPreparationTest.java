package art.arcane.auram.origin;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class OriginPreparationTest {
    private static final ResourceLocation KITCHEN_SINK = ResourceLocation.parse("auram:kitchen_sink");
    private static final ResourceLocation ARISTOCRAT = ResourceLocation.parse("auram:aristocrat");

    @Test
    public void ignoresCachedCastleLandingAndPreservesOtherOrigins() {
        var tag = new CompoundTag();
        var castle = new BlockPos(256, 70, 256);
        var manor = new BlockPos(384, 64, 384);
        tag.putLong("KitchenSinkCastle", castle.asLong());
        tag.putLong(ARISTOCRAT.toString(), manor.asLong());

        var prepared = OriginPreparation.load(tag);
        assertNull(prepared.landing(KITCHEN_SINK));
        assertEquals(manor, prepared.landing(ARISTOCRAT));
    }

    @Test
    public void readsTheNormalKitchenSinkLanding() {
        var tag = new CompoundTag();
        var worldSpawn = new BlockPos(16, 64, 32);
        tag.putLong(KITCHEN_SINK.toString(), worldSpawn.asLong());
        assertEquals(worldSpawn, OriginPreparation.load(tag).landing(KITCHEN_SINK));
    }

    @Test
    public void keepsKitchenSinkSelectableWithoutAPreparedLanding() {
        var tag = new CompoundTag();
        tag.putLong(ARISTOCRAT.toString(), new BlockPos(384, 64, 384).asLong());

        var prepared = OriginPreparation.load(tag);
        assertNull(prepared.landing(KITCHEN_SINK));
        assertTrue(prepared.offersAfterPreparation(KITCHEN_SINK, true));
        assertTrue(prepared.offersAfterPreparation(ARISTOCRAT, false));
        assertFalse(prepared.offersAfterPreparation(ResourceLocation.parse("auram:dune"), false));
    }
}
