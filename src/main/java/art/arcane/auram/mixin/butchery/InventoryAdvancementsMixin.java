package art.arcane.auram.mixin.butchery;

import art.arcane.auram.compat.butchery.AdvancementFoods;
import art.arcane.auram.compat.butchery.StandardContainsInventory;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.eventbus.api.Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.mcreator.butchery.procedures.GrantPlayertickadvancementsProcedure", remap = false)
abstract class InventoryAdvancementsMixin {
    @Inject(method = "execute(Lnet/minecraftforge/eventbus/api/Event;Lnet/minecraft/world/entity/Entity;)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private static void auram$checkFoods(Event event, Entity entity, CallbackInfo ci) {
        if (entity instanceof ServerPlayer player) {
            Inventory inventory = player.getInventory();
            if (inventory.getClass() != Inventory.class || !(inventory instanceof StandardContainsInventory)) return;
            AdvancementFoods.tick(player);
        }
        ci.cancel();
    }
}
