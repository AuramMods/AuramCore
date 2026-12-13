package art.arcane.auram.mixin.naturesaura;

import art.arcane.auram.client.naturesaura.HudEquipment;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import de.ellpeck.naturesaura.events.ClientEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.function.Predicate;

@Mixin(value = ClientEvents.class, remap = false)
abstract class HudEquipmentMixin {
    private static final String LOOKUP = "Lde/ellpeck/naturesaura/Helper;getEquippedItem(Ljava/util/function/Predicate;Lnet/minecraft/world/entity/player/Player;Z)Lnet/minecraft/world/item/ItemStack;";

    @Redirect(method = "onClientTick", at = @At(value = "INVOKE", target = LOOKUP, ordinal = 0))
    private ItemStack auram$findEquipment(Predicate<ItemStack> isCache, Player player, boolean hotbar,
                                          @Share("equipment") LocalRef<HudEquipment> equipment) {
        HudEquipment found = new HudEquipment(player, isCache);
        equipment.set(found);
        return found.cache;
    }

    @Redirect(method = "onClientTick", at = @At(value = "INVOKE", target = LOOKUP, ordinal = 1))
    private ItemStack auram$heldEye(Predicate<ItemStack> predicate, Player player, boolean hotbar,
                                    @Share("equipment") LocalRef<HudEquipment> equipment) {
        return equipment.get().eye;
    }

    @Redirect(method = "onClientTick", at = @At(value = "INVOKE", target = LOOKUP, ordinal = 2))
    private ItemStack auram$heldOcular(Predicate<ItemStack> predicate, Player player, boolean hotbar,
                                       @Share("equipment") LocalRef<HudEquipment> equipment) {
        return equipment.get().ocular;
    }
}
