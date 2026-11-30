package art.arcane.auram.map;

import art.arcane.auram.origin.ZeroDimension;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class DimensionMapPolicyTest {
    @Test
    public void blocksDefaultPocketDimensionsOnly() {
        var rules = DimensionMapPolicy.DEFAULT_BLOCKED;
        assertTrue(DimensionMapPolicy.matches(ResourceLocation.fromNamespaceAndPath("nomadictents", "pocket/another_tent"), rules));
        assertTrue(DimensionMapPolicy.matches(ResourceLocation.fromNamespaceAndPath("compactmachines", "compact_world"), rules));
        assertFalse(DimensionMapPolicy.matches(ResourceLocation.fromNamespaceAndPath("compactmachines", "other"), rules));
        assertFalse(DimensionMapPolicy.matches(ResourceLocation.fromNamespaceAndPath("minecraft", "overworld"), rules));
        assertFalse(DimensionMapPolicy.matches(ResourceLocation.fromNamespaceAndPath("other", "nomadictents"), rules));
    }

    @Test
    public void zeroIsAlwaysBlocked() {
        assertTrue(DimensionMapPolicy.blocked(ZeroDimension.KEY));
    }

    @Test
    public void acceptsExplicitRulesAndAnEmptyPolicy() {
        var dimension = ResourceLocation.fromNamespaceAndPath("custom", "deep/floor");
        assertTrue(DimensionMapPolicy.validRule("custom:deep/floor"));
        assertTrue(DimensionMapPolicy.validRule("custom:*"));
        assertTrue(DimensionMapPolicy.matches(dimension, List.of("custom:deep/floor")));
        assertTrue(DimensionMapPolicy.matches(dimension, List.of("custom:*")));
        assertFalse(DimensionMapPolicy.matches(dimension, List.of()));
        assertFalse(DimensionMapPolicy.matches(dimension, List.of("cus:*")));
        assertFalse(DimensionMapPolicy.validRule("custom:deep/*"));
        assertFalse(DimensionMapPolicy.validRule("custom:"));
        assertFalse(DimensionMapPolicy.validRule("custom::*"));
        assertFalse(DimensionMapPolicy.validRule("missing_namespace"));
    }
}
