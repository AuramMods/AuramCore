package art.arcane.auram.mixin.minecraft;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.HashMap;
import java.util.Map;

@Mixin(CompoundTag.class)
abstract class CompoundTagCopyMixin {
    @Shadow @Final private Map<String, Tag> tags;
    @Unique private static final boolean auram$legacyMapSizing = Runtime.version().feature() < 19;

    @Invoker("<init>")
    static CompoundTag auram$fromCopiedTags(Map<String, Tag> copied) {
        throw new AssertionError();
    }

    /**
     * @author Auram
     * @reason Copy the children into their final map without Guava's transformed entry objects.
     */
    @Overwrite
    public CompoundTag copy() {
        int size = tags.size();
        if (size == 0) return auram$fromCopiedTags(new HashMap<>());
        // HashMap(Map) changed its initial sizing in JDK 19. Match it to retain key iteration order.
        int capacity = auram$legacyMapSizing ? (int) (size / 0.75f + 1.0f) : (int) Math.ceil(size / 0.75d);
        var copied = new HashMap<String, Tag>(capacity);
        for (var entry : tags.entrySet()) {
            copied.put(entry.getKey(), entry.getValue().copy());
        }
        return auram$fromCopiedTags(copied);
    }
}
