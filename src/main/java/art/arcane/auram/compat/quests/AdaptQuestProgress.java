package art.arcane.auram.compat.quests;

import art.arcane.adapt.api.AdaptApi;
import art.arcane.adapt.api.addon.AdaptAddon;
import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerProfile;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.adapt.engine.world.PlayerData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.util.FakePlayer;

import java.util.HashSet;
import java.util.Set;

public final class AdaptQuestProgress {
    private static volatile PlayerSection<Rewards> section;

    private AdaptQuestProgress() {}

    static void install() {
        AdaptApi.addons().install(new AdaptAddon() {
            @Override
            public String namespace() {
                return "auram";
            }

            @Override
            public void register(ContentRegistrar registrar) {
                section = registrar.playerSection("quest_rewards", Rewards.class, Rewards::new);
            }
        });
    }

    static PlayerProfile profile(ServerPlayer player) {
        if (player instanceof FakePlayer || !AdaptApi.isRunning() || AdaptApi.isStopping()) return null;
        return AdaptApi.players().find(player.getUUID()).filter(PlayerProfile::isReady).orElse(null);
    }

    static Rewards rewards(PlayerProfile profile) {
        var active = section;
        return active == null ? null : profile.section(active);
    }

    public static int withPowerBonus(PlayerData data, int base) {
        var active = section;
        return active == null ? base : addPower(base, data.section(active).power);
    }

    private static int addPower(int capacity, int bonus) {
        return (int) Math.min(Integer.MAX_VALUE, (long) capacity + bonus);
    }

    static final class Rewards {
        private final Set<Long> claimed = new HashSet<>();
        private volatile int power;

        boolean hasClaimed(long rewardId) {
            return claimed.contains(rewardId);
        }

        void record(long rewardId, int powerBonus) {
            if (claimed.add(rewardId)) power = addPower(power, powerBonus);
        }
    }
}
