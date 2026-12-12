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
        var rules = DimensionMapPolicy.Rules.compile(DimensionMapPolicy.DEFAULT_BLOCKED);
        assertTrue(rules.matches(ResourceLocation.fromNamespaceAndPath("nomadictents", "pocket/another_tent")));
        assertTrue(rules.matches(ResourceLocation.fromNamespaceAndPath("compactmachines", "compact_world")));
        assertFalse(rules.matches(ResourceLocation.fromNamespaceAndPath("compactmachines", "other")));
        assertFalse(rules.matches(ResourceLocation.fromNamespaceAndPath("minecraft", "overworld")));
        assertFalse(rules.matches(ResourceLocation.fromNamespaceAndPath("other", "nomadictents")));
    }

    @Test
    public void zeroIsAlwaysBlocked() {
        assertTrue(DimensionMapPolicy.blocked(ZeroDimension.ID));
    }

    @Test
    public void acceptsExplicitRulesAndAnEmptyPolicy() {
        var dimension = ResourceLocation.fromNamespaceAndPath("custom", "deep/floor");
        assertTrue(DimensionMapPolicy.validRule("custom:deep/floor"));
        assertTrue(DimensionMapPolicy.validRule("custom:*"));
        assertTrue(DimensionMapPolicy.Rules.compile(List.of("custom:deep/floor")).matches(dimension));
        assertTrue(DimensionMapPolicy.Rules.compile(List.of("custom:*")).matches(dimension));
        assertFalse(DimensionMapPolicy.Rules.compile(List.of()).matches(dimension));
        assertFalse(DimensionMapPolicy.Rules.compile(List.of("cus:*")).matches(dimension));
        assertFalse(DimensionMapPolicy.validRule("custom:deep/*"));
        assertFalse(DimensionMapPolicy.validRule("custom:"));
        assertFalse(DimensionMapPolicy.validRule("custom::*"));
        assertFalse(DimensionMapPolicy.validRule("missing_namespace"));
    }
}
