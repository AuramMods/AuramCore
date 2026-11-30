package art.arcane.auram.compat.terramity;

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

public final class AdventuringAdaptations {
    private static final Id SKILL = Id.parse(AdventuringProgress.SKILL.toString());

    private AdventuringAdaptations() {}

    public enum Perk {
        PROSPECT("prospectors_edge", "Prospector's Edge", "ruby", "ore/any",
                "Harvest a Terramity ore with a suitable tool.", "Save pickaxe wear on %d%% of eligible ore breaks", 16, 32, 48),
        DASH("short_step", "Short Step", "sarashi", "dash/completed",
                "Complete a Terramity dash with a Curio equipped.", "Reduce the native dash cooldown by %d%%", 10, 20, 30),
        MARK("steady_mark", "Steady Mark", "gold_round", "round/landed",
                "Land Terramity ammunition on a hostile mob.", "Increase eligible landed ammunition damage by %d%%", 8, 16, 24),
        MUSIC("lasting_encore", "Lasting Encore", "music_sheet_of_tempo", "music/support",
                "Finish an Ocarina cast that applies a support buff.", "Extend timed Ocarina support buffs by %d%%", 20, 40, 60),
        FAIRY("fairy_keeper", "Fairy Keeper", "pink_fairy_bottle", "fairy/healed",
                "Restore health by opening a Pink Fairy Bottle.", "Restore %d extra health with a Pink Fairy", 1, 2, 3),
        DECAY("patient_decay", "Patient Decay", "perish_staff", "perish/converted",
                "Decay Bedrock or Black Matter Ore with the Perish Staff.", "Save the Perish Staff charge on %d%% of successful casts", 20, 40, 60);

        private final Id id;
        private final String name;
        private final Id item;
        private final String proof;
        private final String description;
        private final String lore;
        private final int[] benefits;

        Perk(String path, String name, String item, String proof, String description, String lore, int... benefits) {
            id = Id.of("auram", "adventuring/" + path);
            this.name = name;
            this.item = Id.of(AdventuringProgress.MOD, item);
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
            registrar.adaptation(SKILL, perk.id, () -> new AdventuringPerk(perk));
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
        return AdventuringProgress.has(player, perk.proof);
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

    private static final class AdventuringPerk extends SimpleAdaptation<RankedConfig> {
        private final Perk perk;

        private AdventuringPerk(Perk perk) {
            super(perk.id);
            this.perk = perk;
            registerConfiguration(RankedConfig.class);
            setIcon(Icon.item(perk.item).sprite(Id.of("auram", "gui/adaptation/" + perk.id.path())));
        }

        @Override
        public void addStats(int level, StatLines lines) {
            lines.addLore(perk.lore.formatted(perk.atRank(Math.max(1, level))));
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
