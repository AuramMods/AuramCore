package art.arcane.auram.origin;

import art.arcane.auram.Auram;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class ZeroDimension {
    public static final ResourceLocation ID = new ResourceLocation(Auram.MODID, "zero");
    public static final Vec3 START = new Vec3(0, 16, 0);

    private ZeroDimension() {}

    public static ResourceKey<Level> key() {
        return ResourceKey.create(Registries.DIMENSION, ID);
    }

    public static boolean contains(Level level) {
        return level != null && ID.equals(level.dimension().location());
    }
}
