package art.arcane.auram.compat.thaumcraft;

import art.arcane.adapt.api.AdaptApi;
import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.content.AdaptationConfig;
import art.arcane.adapt.api.content.SimpleAdaptation;
import art.arcane.adapt.api.content.StatLines;
import art.arcane.adapt.api.event.AdaptationLearnEvent;
import art.arcane.adapt.api.preference.CommonPreferences;
import art.arcane.adapt.api.preference.PlayerPreference;
import art.arcane.adapt.api.text.MessageBundle;
import art.arcane.adapt.mod.platform.entity.ModPlayerRef;
import art.arcane.adapt.platform.event.Handle;
import art.arcane.adapt.platform.value.Id;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.OverlayPreference;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;

import java.util.List;
import java.util.Objects;

public final class ThaumcraftAdaptations {
    private static final String DATA = "auram.thaumcraft.adaptations";
    private static final ResourceLocation OUTER_LANDS = research("outer_lands");
    private static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "thaumaturge");
    private static final Id SKILL_ID = Id.parse(SKILL.toString());

    private ThaumcraftAdaptations() {}

    public enum Ability {
        SENSE("thaumic_sense", "Thaumic Sense", "spyglass",
                "See the aura and hidden details normally shown by Goggles of Revealing. Rank 2 unlocks Flux Radar in the map and minimap.",
                "Discover your first vis crystal.",
                "Revealing overlays. Flux Radar on the map and minimap requires rank 2.",
                "Revealing overlays, discovery scans, a 60% catch-up batch every minute, and Flux Radar on the map and minimap"),
        FORTITUDE("deep_fortitude", "Deep Fortitude", "shield",
                "Resist incoming Warp and recover from temporary Warp faster.",
                "Experience Warp firsthand.",
                "20% less incoming Warp and 33% faster temporary Warp decay",
                "40% less incoming Warp and 67% faster temporary Warp decay",
                "60% less incoming Warp and 100% faster temporary Warp decay"),
        STEADY_HAND("steady_hand", "Steady Hand", "amethyst_shard",
                "Steady the Runic Matrix when you personally start an infusion.",
                "Successfully complete an infusion.",
                "+0.75 starting stability", "+1.25 starting stability", "+1.75 starting stability"),
        ACCOUNTANT("essentia_accountant", "Essentia Accountant", "glass_bottle",
                "Pin one essentia requirement and check how much nearby labelled jars hold.",
                "Complete Warded Jars and Labels.",
                "8-block search radius", "12-block search radius", "16-block search radius"),
        CONSERVATION("primal_conservation", "Primal Conservation", "blaze_rod",
                "Recover a small share of the vis used by a successful non-combat wand cast.",
                "Build a Recharge Pedestal.",
                "Up to 10% refund, 10-second cooldown", "Up to 16% refund, 8-second cooldown", "Up to 24% refund, 6-second cooldown"),
        FOREMAN("golem_foreman", "Golem Foreman", "bell",
                "Hold a golem bell and look at your golem to inspect the first blocked step of its route.",
                "Complete Golem Logistics.",
                "8-block inspection range", "12-block inspection range", "16-block inspection range"),
        CARTOGRAPHER("rift_cartographer", "Rift Cartographer", "compass",
                "Keep a bearing to the most recent nearby flux rift you scanned.",
                "Return from the Outer Lands.",
                "24 blocks for 20 seconds", "32 blocks for 35 seconds", "48 blocks for 50 seconds");

        private final Id id;
        private final String name;
        private final Id fallbackIcon;
        private final String description;
        private final String unlock;
        private final String[] ranks;

        Ability(String path, String name, String fallbackIcon, String description, String unlock, String... ranks) {
            this.id = Id.of("auram", "thaumaturge/" + path);
            this.name = name;
            this.fallbackIcon = Id.minecraft(fallbackIcon);
            this.description = description;
            this.unlock = unlock;
            this.ranks = ranks;
        }
    }

    static void register(ContentRegistrar registrar) {
        var messages = MessageBundle.builder();
        for (Ability ability : Ability.values()) {
            String prefix = "adaptation." + ability.id.path().replace('/', '.');
            messages.message(prefix + ".name", ability.name);
            messages.message(prefix + ".description", ability.description + " " + ability.unlock);
            registrar.adaptation(SKILL_ID, ability.id, () -> ability == Ability.SENSE
                    ? new Perk<>(ability, SenseConfig.class) : new Perk<>(ability, RankedConfig.class));
        }
        registrar.messages(messages.build());
        registrar.listener(new Unlocks());
    }

    static void onPedestalPlaced(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !(player instanceof FakePlayer)
                && research("recharge_pedestal").equals(BuiltInRegistries.BLOCK.getKey(event.getPlacedBlock().getBlock()))) {
            mark(player, "placed_pedestal");
        }
    }

    static void onDimensionChanged(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !(player instanceof FakePlayer)
                && OUTER_LANDS.equals(event.getFrom().location()) && knows(player, "enter_outer_lands")) {
            mark(player, "returned_from_outer_lands");
        }
    }

    public static int rank(ServerPlayer player, Ability ability) {
        var profile = AuramAdapt.profile(player);
        if (profile == null || !AuramSkills.permits(profile, SKILL_ID)) return 0;
        var adaptation = AdaptApi.content().adaptation(ability.id).orElse(null);
        if (adaptation == null) return 0;
        int level = Math.min(ability.ranks.length, adaptation.getActiveLevel(profile.player()));
        while (level > 0 && !qualifies(player, ability, level)) level--;
        return level;
    }

    private static boolean qualifies(ServerPlayer player, Ability ability, int level) {
        return switch (ability) {
            case SENSE -> level == 1 ? knows(player, "gotcrystals") : completed(player, "first_steps");
            case FORTITUDE -> completed(player, "warp") || playerData(player).getBoolean("experienced_warp");
            case STEADY_HAND -> ThaumcraftProgress.hasInfused(player);
            case ACCOUNTANT -> completed(player, "warded_jars");
            case CONSERVATION -> completed(player, "recharge_pedestal")
                    && (knows(player, "crafted/thaumaturge/recharge_pedestal") || playerData(player).getBoolean("placed_pedestal"));
            case FOREMAN -> completed(player, "golem_logistics");
            case CARTOGRAPHER -> playerData(player).getBoolean("returned_from_outer_lands")
                    || (!OUTER_LANDS.equals(player.level().dimension().location()) && knows(player, "enter_outer_lands"));
        };
    }

    static boolean knows(ServerPlayer player, String research) {
        return ThaumcraftProgress.hasResearch(player, research(research), true);
    }

    private static boolean completed(ServerPlayer player, String research) {
        return ThaumcraftProgress.hasResearch(player, research(research), false);
    }

    static ResourceLocation research(String path) {
        return ResourceLocation.fromNamespaceAndPath("thaumaturge", path);
    }

    static CompoundTag playerData(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(DATA);
    }

    static void save(ServerPlayer player, CompoundTag section) {
        var playerTag = player.getPersistentData();
        var persisted = playerTag.getCompound(Player.PERSISTED_NBT_TAG);
        persisted.put(DATA, section);
        playerTag.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    public static void markWarp(ServerPlayer player) {
        mark(player, "experienced_warp");
    }

    private static void mark(ServerPlayer player, String key) {
        var state = playerData(player);
        if (!state.getBoolean(key)) {
            state.putBoolean(key, true);
            save(player, state);
        }
    }

    public static int incomingWarp(ServerPlayer player, int amount, WarpType type) {
        if (amount <= 0 || player instanceof FakePlayer) return amount;
        int rank = rank(player, Ability.FORTITUDE);
        if (rank == 0) return amount;
        String key = "warp_discount_" + type.name();
        return amount - accrue(player, key, (long) amount * rank * 2, 10);
    }

    public static int temporaryDecay(ServerPlayer player, int amount) {
        if (amount != -1 || WarpHelper.getWarp(player).get(WarpType.TEMPORARY) <= 1) return amount;
        int rank = rank(player, Ability.FORTITUDE);
        return rank == 0 ? amount : amount - accrue(player, "warp_decay", rank * 2L, 6);
    }

    private static int accrue(ServerPlayer player, String key, long numerator, int denominator) {
        var state = playerData(player);
        long total = numerator + state.getInt(key);
        state.putInt(key, (int) (total % denominator));
        save(player, state);
        return (int) (total / denominator);
    }

    public static final class Unlocks {
        @Handle
        public void beforeLearn(AdaptationLearnEvent event) {
            if (!SKILL_ID.equals(event.skill()) || event.forced()) return;
            if (!(event.player() instanceof ModPlayerRef playerRef)) return;
            ServerPlayer player = playerRef.handle();
            for (Ability ability : Ability.values()) {
                if (!Objects.equals(event.adaptation(), ability.id) || qualifies(player, ability, event.level())) continue;
                event.setCancelled(true);
                String hint = ability == Ability.SENSE && event.level() >= 2
                        ? "Complete First Steps using a Thaumometer." : ability.unlock;
                player.displayClientMessage(Component.literal(hint), true);
                return;
            }
        }
    }

    private static final class Perk<T extends RankedConfig> extends SimpleAdaptation<T> {
        private static final List<PlayerPreference<?>> SENSE_PREFERENCES =
                List.of(CommonPreferences.ENABLED, OverlayPreference.FLUX_RADAR.define());
        private final Ability ability;

        private Perk(Ability ability, Class<T> config) {
            super(ability.id);
            this.ability = ability;
            registerConfiguration(config);
            setIcon(ability.fallbackIcon);
        }

        @Override
        public List<PlayerPreference<?>> getPlayerPreferences() {
            return ability == Ability.SENSE ? SENSE_PREFERENCES : super.getPlayerPreferences();
        }

        @Override
        public void addStats(int level, StatLines lines) {
            lines.addLore(ability.ranks[Math.max(1, Math.min(level, ability.ranks.length)) - 1]);
            if (ability == Ability.SENSE && level > 1) lines.addLore("Unlocks after First Steps.");
        }
    }

    public static class RankedConfig extends AdaptationConfig {
        public RankedConfig() {
            initialCost = 1;
            baseCost = 2;
            maxLevel = 3;
        }
    }

    public static final class SenseConfig extends RankedConfig {
        public SenseConfig() {
            maxLevel = 2;
        }
    }
}
