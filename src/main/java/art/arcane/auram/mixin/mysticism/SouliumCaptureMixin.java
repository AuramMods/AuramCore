package art.arcane.auram.mixin.mysticism;

import art.arcane.auram.compat.adapt.GameplaySkillXp;
import art.arcane.auram.compat.mysticism.MysticismAdaptations;
import art.arcane.auram.compat.mysticism.MysticismProgress;
import com.blakebr0.mysticalagriculture.api.soul.ISoulSiphoningItem;
import com.blakebr0.mysticalagriculture.api.util.MobSoulUtils;
import com.blakebr0.mysticalagriculture.handler.MobSoulHandler;
import com.blakebr0.mysticalagriculture.item.SoulJarItem;
import com.blakebr0.mysticalagriculture.item.SouliumDaggerItem;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = MobSoulHandler.class, remap = false)
abstract class SouliumCaptureMixin {
    @WrapMethod(method = "onLivingDeath")
    private void auram$soulsCredited(LivingDeathEvent event, Operation<Void> original) {
        var attacker = event.getSource().getEntity();
        if (!(attacker instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)
                || !(player.getMainHandItem().getItem() instanceof SouliumDaggerItem)) {
            original.call(event);
            return;
        }
        double before = auram$totalSouls(player);
        original.call(event);
        if (auram$totalSouls(player) <= before) return;

        var entity = BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType());
        MysticismProgress.work(player, "soul/" + entity, 9, "souls", 1, 26);
        MysticismProgress.work(player, "soul/captured", 12, "souls", 0, 0);
        if (player.getInventory().items.stream().anyMatch(stack ->
                stack.getItem() instanceof SoulJarItem && MobSoulUtils.isJarFull(stack))) {
            MysticismProgress.work(player, "soul/full", 17, "souls", 0, 0);
        }
    }

    @WrapOperation(method = "onLivingDeath", at = @At(value = "INVOKE",
            target = "Lcom/blakebr0/mysticalagriculture/handler/MobSoulHandler;getSoulSiphonerTotal(Lcom/blakebr0/mysticalagriculture/api/soul/ISoulSiphoningItem;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;)D"), require = 1)
    private double auram$resonance(ISoulSiphoningItem tool, ItemStack stack, LivingEntity entity,
                                   Operation<Double> original, LivingDeathEvent event) {
        double result = original.call(tool, stack, entity);
        if (tool instanceof SouliumDaggerItem && event.getSource().getEntity() instanceof ServerPlayer player) {
            int percent = MysticismAdaptations.benefit(player, MysticismAdaptations.Perk.SOUL);
            if (percent > 0 && result < Double.MAX_VALUE / 2) result *= (1 + percent / 100.0);
        }
        return result;
    }

    @Unique
    private static double auram$totalSouls(ServerPlayer player) {
        return player.getInventory().items.stream()
                .filter(stack -> stack.getItem() instanceof SoulJarItem)
                .mapToDouble(MobSoulUtils::getSouls)
                .sum();
    }
}
