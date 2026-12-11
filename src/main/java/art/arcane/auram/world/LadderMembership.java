package art.arcane.auram.world;

import net.minecraft.tags.TagKey;
import java.util.Set;

public interface LadderMembership {
    boolean auram$isMidnightLadder(TagKey<?> ladderTag);

    record Entry(Set<?> tags, TagKey<?> key, boolean member) {}
}
