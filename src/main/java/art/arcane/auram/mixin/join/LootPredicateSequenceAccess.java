package art.arcane.auram.mixin.join;

import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.world.level.storage.loot.LootDataManager$CompositePredicate")
public interface LootPredicateSequenceAccess {
    @Accessor("terms")
    LootItemCondition[] auram$terms();
}
