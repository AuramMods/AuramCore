package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.chronos.Lifetime;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.concurrent.atomic.AtomicLong;

@Mixin(Entity.class)
abstract class ChronosLifetime implements Lifetime {
    @Unique private static final AtomicLong auram$births = new AtomicLong();
    @Unique private long auram$birth;

    @Override public long auram$chronosLifetime() {
        if (auram$birth == 0) auram$birth = auram$births.incrementAndGet();
        return auram$birth;
    }
}
