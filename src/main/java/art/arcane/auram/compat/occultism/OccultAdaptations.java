package art.arcane.auram.compat.occultism;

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
import net.minecraft.world.entity.player.Player;

public final class OccultAdaptations {
    private static final Id SKILL = Id.parse(OccultProgress.SKILL.toString());

    private OccultAdaptations() {}

    public enum Perk {
        EMBER("ember_reader", "Ember Reader", "datura", "fire/convert",
                "Convert a personally thrown ingredient in Spirit Fire.", "Earn %d ordinary XP from eligible later Spirit Fire conversions", 1, 2, 3),
        CHALK("chalk_keeper", "Chalk Keeper", "chalk_white", "chalk/mark",
                "Draw a new pentacle mark with paid native Chalk.", "Save native chalk wear on %d%% of qualified strokes", 15, 30, 45),
        RITES("well_timed_rites", "Well-Timed Rites", "golden_sacrificial_bowl", "ritual/complete",
                "Finish a fully paid native ritual.", "Shorten the casting cadence by %d%% on subsequent timed rituals", 10, 20, 30),
        CRUSHER("crusher_rapport", "Crusher Rapport", "book_of_binding_bound_foliot", "crusher/work",
                "A crusher bound to you must pay an input and produce a result.", "Your crusher's existing work cycle is %d%% shorter", 10, 20, 30),
        LAMP("lamp_steward", "Lamp Steward", "miner_foliot_unspecialized", "miner/output",
                "Your placed Dimensional Mineshaft must accept a mined result.", "Save lamp wear on %d%% of operations that accepted output", 10, 20, 30),
        TENDER("spirit_tender", "Spirit Tender", "demons_dream_essence", "spirit/heal",
                "Heal a damaged supported spirit using a native reagent.", "A successful native offering restores %d extra health", 1, 2, 3);

        private final Id id;
        private final String name;
        private final Id item;
        private final String proof;
        private final String description;
        private final String lore;
        private final int[] benefits;

        Perk(String path, String name, String item, String proof, String description, String lore, int... benefits) {
            id = Id.of("auram", "occult/" + path);
            this.name = name;
            this.item = Id.of(OccultProgress.MOD, item);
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
            registrar.adaptation(SKILL, perk.id, () -> new OccultPerk(perk));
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

    private static boolean available(ServerPlayer player, Perk perk) {
        return OccultProgress.has(player, perk.proof);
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

    private static final class OccultPerk extends SimpleAdaptation<RankedConfig> {
        private final Perk perk;

        private OccultPerk(Perk perk) {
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
