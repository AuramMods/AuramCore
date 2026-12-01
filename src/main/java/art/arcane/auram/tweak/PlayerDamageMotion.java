package art.arcane.auram.tweak;

import art.arcane.auram.Auram;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Auram.MODID)
public final class PlayerDamageMotion {
    private PlayerDamageMotion() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void cancelCombatKnockback(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof Player) event.setCanceled(true);
    }

    public record Snapshot(Vec3 velocity, boolean hurtMarked, boolean hasImpulse) {
        public Snapshot(Player player) {
            this(player.getDeltaMovement(), player.hurtMarked, player.hasImpulse);
        }

        public void restore(Player player) {
            if (player.getDeltaMovement() != velocity) player.setDeltaMovement(velocity);
            // Damage can request a motion packet even if knockback was canceled.
            player.hurtMarked = hurtMarked;
            player.hasImpulse = hasImpulse;
        }
    }
}
