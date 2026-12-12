package art.arcane.auram.compat.butchery;

import net.mcreator.butchery.configuration.ButcheryconfigConfiguration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.PlayerInvWrapper;

public enum WeightedCarcass {
    LEVEL_ONE("weighted_carcass_l"), LEVEL_TWO("weighted_carcass_ll");

    private final TagKey<Item> tag;

    WeightedCarcass(String path) {
        tag = ItemTags.create(new ResourceLocation("butchery", path));
    }

    public void apply(Entity entity) {
        if (!(entity instanceof LivingEntity living) || living.level().isClientSide()
                || creative(living) || !ButcheryconfigConfiguration.WEIGHTED_CARCASS.get()) return;
        IItemHandler items = living.getCapability(ForgeCapabilities.ITEM_HANDLER).orElse(null);
        if (items == null) return;
        // A custom provider can change eligibility while reading a slot. Only the
        // stock player inventory and its plain read-only access path can skip this scan.
        if (this == LEVEL_ONE && items.getClass() == PlayerInvWrapper.class && living instanceof Player player
                && player.getInventory().getClass() == Inventory.class && living.hasEffect(MobEffects.DAMAGE_BOOST)) return;

        for (int slot = 0; slot < items.getSlots(); slot++) {
            if (!items.getStackInSlot(slot).is(tag) || creative(living) || living.level().isClientSide()) continue;
            MobEffectInstance strength = living.getEffect(MobEffects.DAMAGE_BOOST);
            int slowness = this == LEVEL_ONE ? 0 : 1;
            if (strength != null) {
                if (this == LEVEL_ONE || strength.getAmplifier() == 1) continue;
                if (strength.getAmplifier() == 0) slowness = 0;
            }
            living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 3, slowness, false, false));
        }
    }

    private static boolean creative(LivingEntity entity) {
        return entity instanceof Player player && player.getAbilities().instabuild;
    }
}
