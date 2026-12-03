package art.arcane.auram.util;

import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.structures.*;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.function.Supplier;

/**
 * Lithostitched replaces vanilla jigsaw generation and can invoke another structure's callback.
 * Guard both entry points and other unproven generators with the same monitor, including vanilla
 * generators with static piece state. Audited generators and the rest of the pipeline bypass it.
 */
public final class StructureLocks {
    private static final Set<Class<?>> CONCURRENT = Set.of(
            BuriedTreasureStructure.class, DesertPyramidStructure.class, IglooStructure.class,
            JungleTempleStructure.class, MineshaftStructure.class, NetherFossilStructure.class, OceanMonumentStructure.class,
            OceanRuinStructure.class, RuinedPortalStructure.class, ShipwreckStructure.class, SwampHutStructure.class,
            WoodlandMansionStructure.class);
    private static final Object SHARED_GENERATORS = new Object();

    private StructureLocks() {}

    public static <T> T withGenerationLock(@Nullable Structure structure, Supplier<T> operation) {
        if (structure == null || CONCURRENT.contains(structure.getClass())) return operation.get();
        synchronized (SHARED_GENERATORS) {
            return operation.get();
        }
    }
}
