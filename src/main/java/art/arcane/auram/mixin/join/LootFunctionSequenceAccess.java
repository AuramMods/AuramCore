package art.arcane.auram.mixin.join;

import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.world.level.storage.loot.LootDataManager$FunctionSequence")
public interface LootFunctionSequenceAccess {
    @Accessor("functions")
    LootItemFunction[] auram$functions();
}
