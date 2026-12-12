package art.arcane.auram.mixin.minecraft;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.RandomAccess;

@Mixin(EntitySelector.class)
abstract class EntitySelectorMixin {
    @Unique private static final List<Entity> auram$emptySelection = Collections.unmodifiableList(Collections.emptyList());

    @Shadow protected abstract List<? extends Entity> findEntitiesRaw(CommandSourceStack source) throws CommandSyntaxException;

    /**
     * @author Auram
     * @reason Filter the already sorted and limited raw selection without a stream.
     */
    @Overwrite
    public List<? extends Entity> findEntities(CommandSourceStack source) throws CommandSyntaxException {
        List<? extends Entity> candidates = findEntitiesRaw(source);
        int size = candidates.size();
        if (size == 0) return auram$emptySelection;

        Iterator<? extends Entity> iterator = candidates instanceof RandomAccess ? null : candidates.iterator();
        Entity first = null;
        ArrayList<Entity> matches = null;
        for (int i = 0; i < size; i++) {
            Entity candidate = iterator == null ? candidates.get(i) : iterator.next();
            if (!candidate.getType().isEnabled(source.enabledFeatures())) continue;

            if (first == null) {
                first = candidate;
            } else {
                if (matches == null) {
                    matches = new ArrayList<>(Math.min(size, 16));
                    matches.add(first);
                }
                matches.add(candidate);
            }
        }
        if (matches == null) {
            return first == null ? auram$emptySelection : Collections.unmodifiableList(Collections.singletonList(first));
        }
        matches.trimToSize();
        return Collections.unmodifiableList(matches);
    }
}
