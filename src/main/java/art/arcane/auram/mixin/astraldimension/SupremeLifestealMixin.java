package art.arcane.auram.mixin.astraldimension;

import net.mcreator.astraldimension.init.AstralDimensionModItems;
import net.mcreator.astraldimension.init.AstralDimensionModMobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "net.mcreator.astraldimension.procedures.SupremeLifestealProcedure", remap = false)
abstract class SupremeLifestealMixin {
    /**
     * @author Auram
     * @reason Only search for an eligible victim and resolve the original nearest player once.
     */
    @Overwrite
    private static void execute(Event event, LevelAccessor world, double x, double y, double z, Entity entity) {
        if (!(entity instanceof Mob mob) || mob.level().isClientSide()
                || !(mob.getTarget() instanceof Player target) || mob.hasEffect(MobEffects.WITHER)) return;

        Item helmet = AstralDimensionModItems.SUPREME_HELMET.get();
        if (mob.getItemBySlot(EquipmentSlot.HEAD).getItem() == helmet
                || target.getItemBySlot(EquipmentSlot.HEAD).getItem() != helmet
                || !target.hasEffect(AstralDimensionModMobEffects.LIFESTEAL.get())) return;

        AABB bounds = AABB.ofSize(new Vec3(x, y, z), 40, 40, 40);
        Player nearest = null;
        double best = 0;
        for (Player player : world.getEntitiesOfClass(Player.class, bounds, candidate -> true)) {
            double distance = player.distanceToSqr(x, y, z);
            if (nearest == null || Double.compare(distance, best) < 0) {
                nearest = player;
                best = distance;
            }
        }
        if (nearest != target) return;
        mob.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 3, false, false));
        if (!mob.level().isClientSide()) {
            mob.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 3, false, false));
        }
    }
}
