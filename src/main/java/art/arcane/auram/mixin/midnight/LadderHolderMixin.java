package art.arcane.auram.mixin.midnight;

import art.arcane.auram.world.LadderMembership;
import net.minecraft.core.Holder;
import net.minecraft.tags.TagKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import java.util.Set;

@Mixin(Holder.Reference.class)
abstract class LadderHolderMixin<T> implements LadderMembership {
    @Shadow private Set<TagKey<T>> tags;
    @Unique private LadderMembership.Entry auram$ladder;

    @Override
    public boolean auram$isMidnightLadder(TagKey<?> key) {
        // bindTags replaces the whole immutable set. Readers may safely compute the same entry.
        Set<TagKey<T>> current = tags;
        var cached = auram$ladder;
        if (cached != null && cached.tags() == current && cached.key() == key) return cached.member();
        boolean member = current.contains(key);
        auram$ladder = new LadderMembership.Entry(current, key, member);
        return member;
    }
}
