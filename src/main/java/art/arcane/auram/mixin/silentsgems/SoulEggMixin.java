package art.arcane.auram.mixin.silentsgems;

import art.arcane.auram.compat.silentsgems.SoulEggIndex;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.SpawnEggItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "net.silentchaos512.gems.soul.Soul", remap = false)
abstract class SoulEggMixin {
    @WrapMethod(method = "getSpawnEggForType")
    private static SpawnEggItem auram$lookupEgg(EntityType<?> type, Operation<SpawnEggItem> original) {
        return SoulEggIndex.lookup(type, original);
    }
}
