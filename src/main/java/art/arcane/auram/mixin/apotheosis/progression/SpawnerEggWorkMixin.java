package art.arcane.auram.mixin.apotheosis.progression;

import art.arcane.auram.compat.apotheology.ApotheologyProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.shadowsoffire.apotheosis.spawn.spawner.ApothSpawnerTile;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(SpawnEggItem.class)
abstract class SpawnerEggWorkMixin {
    @WrapMethod(method = "useOn")
    private InteractionResult auram$changedSpawner(UseOnContext ctx, Operation<InteractionResult> original) {
        if (ctx.getLevel().isClientSide || !(ctx.getLevel().getBlockEntity(ctx.getClickedPos()) instanceof ApothSpawnerTile tile)) {
            return original.call(ctx);
        }
        String before = auram$selectedType(tile);
        InteractionResult result = original.call(ctx);
        if (result.consumesAction() && !before.equals(auram$selectedType(tile))) ApotheologyProgress.spawnerEgg(ctx.getPlayer());
        return result;
    }

    @Unique
    private static String auram$selectedType(ApothSpawnerTile spawner) {
        return spawner.saveWithoutMetadata().getCompound("SpawnData").getCompound("entity").getString("id");
    }
}
