package art.arcane.auram.origin;

import art.arcane.auram.Auram;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.concurrent.TimeUnit;

@Mod.EventBusSubscriber(modid = Auram.MODID)
public final class OriginSpawnProtection {
    private static final String EXPIRES_AT = "SpawnProtectionUntil";
    private static final long INITIAL_MILLIS = TimeUnit.MINUTES.toMillis(10);
    private static final long PLAYING_MILLIS = TimeUnit.SECONDS.toMillis(30);

    private OriginSpawnProtection() {}

    static void begin(ServerPlayer player) {
        setExpiration(player, System.currentTimeMillis() + INITIAL_MILLIS);
    }

    static void startedPlaying(ServerPlayer player) {
        if (ZeroDimension.contains(player.level()) || OriginReset.pending(player)) return;
        long expiration = OriginApi.profile(player).getLong(EXPIRES_AT);
        long shorter = System.currentTimeMillis() + PLAYING_MILLIS;
        if (shorter < expiration) setExpiration(player, shorter);
    }

    static boolean active(ServerPlayer player) {
        return OriginApi.profile(player).getLong(EXPIRES_AT) > System.currentTimeMillis();
    }

    private static void setExpiration(ServerPlayer player, long time) {
        var profile = OriginApi.profile(player);
        profile.putLong(EXPIRES_AT, time);
        OriginApi.save(player, profile);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void preventDamage(LivingAttackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && active(player)) {
            event.setCanceled(true);
            if (event.getSource().is(DamageTypes.IN_WALL) && player.level() == OriginHome.deathFallbackLevel(player)) {
                OriginHome.returnToOrigin(player);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void preventDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && active(player)) {
            event.setCanceled(true);
            if (player.getHealth() <= 0) player.setHealth(player.getMaxHealth());
        }
    }
}
