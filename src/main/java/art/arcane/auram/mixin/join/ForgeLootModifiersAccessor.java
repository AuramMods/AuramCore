package art.arcane.auram.mixin.join;

import net.minecraftforge.common.ForgeInternalHandler;
import net.minecraftforge.common.loot.LootModifierManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = ForgeInternalHandler.class, remap = false)
public interface ForgeLootModifiersAccessor {
    @Invoker("getLootModifierManager")
    static LootModifierManager auram$lootModifiers() {
        throw new AssertionError();
    }
}
