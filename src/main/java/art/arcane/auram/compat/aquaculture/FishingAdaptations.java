package art.arcane.auram.compat.aquaculture;

import art.arcane.adapt.api.AdaptApi;
import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.asset.Icon;
import art.arcane.adapt.api.content.AdaptationConfig;
import art.arcane.adapt.api.content.SimpleAdaptation;
import art.arcane.adapt.api.content.StatLines;
import art.arcane.adapt.api.event.AdaptationLearnEvent;
import art.arcane.adapt.api.text.MessageBundle;
import art.arcane.adapt.mod.platform.entity.ModPlayerRef;
import art.arcane.adapt.platform.event.Handle;
import art.arcane.adapt.platform.value.Id;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;

public final class FishingAdaptations {
    private static final Id SKILL = Id.parse(FishingProgress.SKILL.toString());

    private FishingAdaptations() {}

    public enum Perk {
        FLOAT("patient_float", "Patient Float", "redstone_hook", "catch/aqua_rod",
                "Land a fish with an Aquaculture rod.", "Keep an actual bite active for %d extra ticks", 4, 8, 12),
        BAIT("bait_keeper", "Bait Keeper", "leech", "catch/baited",
                "Use a baited rod to land a catch.", "Save a native bait charge %d%% of the time", 20, 40, 60),
        FERRULE("sturdy_ferrule", "Sturdy Ferrule", "diamond_hook", "catch/hook",
                "Land a catch with an equipped Hook.", "Avoid %d%% of ordinary Aquaculture rod wear charges", 20, 40, 60),
        WORM("worm_cultivator", "Worm Cultivator", "worm_farm", "bait/harvest",
                "Take a real Worm from a Worm Farm.", "Get one extra Worm on %d%% of manual harvests", 20, 40, 60),
        GALLEY("dockside_cook", "Dockside Cook", "sushi", "galley/sushi",
                "Prepare Sushi or Turtle Soup in the crafting grid.", "Gain %s more saturation from a galley meal", 1, 2, 3),
        CURRENT("current_rider", "Current Rider", "neptunium_boots", "deepwater/dive",
                "Dive underwater with Neptunium Boots and a Chestplate supplying Water Breathing.",
                "Gain %s swim speed in Neptunium Boots while submerged", 1, 2, 3);

        private final Id id;
        private final String name;
        private final Id item;
        private final String proof;
        private final String description;
        private final String lore;
        private final int[] benefits;

        Perk(String path, String name, String item, String proof, String description, String lore, int... benefits) {
            id = Id.of("auram", "fishing/" + path);
            this.name = name;
            this.item = Id.of(FishingProgress.MOD, item);
            this.proof = proof;
            this.description = description;
            this.lore = lore;
            this.benefits = benefits;
        }

        private int atRank(int rank) {
            return rank <= 0 ? 0 : benefits[Math.min(rank, benefits.length) - 1];
        }
    }

    static void register(ContentRegistrar registrar) {
        var messages = MessageBundle.builder();
        for (Perk perk : Perk.values()) {
            String key = "adaptation." + perk.id.path().replace('/', '.');
            messages.message(key + ".name", perk.name);
            messages.message(key + ".description", perk.description);
            registrar.adaptation(SKILL, perk.id, () -> new FishingPerk(perk));
        }
        registrar.messages(messages.build());
        registrar.listener(new Unlocks());
    }

    public static int benefit(Player actor, Perk perk) {
        if (!(actor instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player) || !available(player, perk)) return 0;
        var profile = AuramAdapt.profile(player);
        if (profile == null || !AuramSkills.permits(profile, SKILL)) return 0;
        return AdaptApi.content().adaptation(perk.id)
                .map(adaptation -> perk.atRank(adaptation.getActiveLevel(profile.player()))).orElse(0);
    }

    public static boolean savesCharge(Player player, Perk perk, int charge, RandomSource random) {
        int chance = charge > 0 ? benefit(player, perk) : 0;
        return chance > 0 && random.nextInt(100) < chance;
    }

    private static boolean available(ServerPlayer player, Perk perk) {
        return FishingProgress.has(player, perk.proof)
                || perk == Perk.GALLEY && FishingProgress.has(player, "galley/soup");
    }

    public static final class Unlocks {
        @Handle
        public void onLearn(AdaptationLearnEvent event) {
            if (!SKILL.equals(event.skill()) || event.forced()
                    || !(event.player() instanceof ModPlayerRef reference)) return;
            for (Perk perk : Perk.values()) {
                if (!perk.id.equals(event.adaptation())) continue;
                if (!available(reference.handle(), perk)) {
                    event.setCancelled(true);
                    reference.handle().displayClientMessage(Component.literal(perk.description), true);
                }
                return;
            }
        }
    }

    private static final class FishingPerk extends SimpleAdaptation<RankedConfig> {
        private final Perk perk;

        private FishingPerk(Perk perk) {
            super(perk.id);
            this.perk = perk;
            registerConfiguration(RankedConfig.class);
            setIcon(Icon.item(perk.item).sprite(Id.of("auram", "gui/adaptation/" + perk.id.path())));
        }

        @Override
        public void addStats(int level, StatLines lines) {
            int benefit = perk.atRank(Math.max(1, level));
            Object amount = switch (perk) {
                case GALLEY -> benefit * 0.5F;
                case CURRENT -> benefit / 10F;
                default -> benefit;
            };
            lines.addLore(perk.lore.formatted(amount));
        }
    }

    public static final class RankedConfig extends AdaptationConfig {
        public RankedConfig() {
            initialCost = 1;
            baseCost = 2;
            maxLevel = 3;
        }
    }
}
