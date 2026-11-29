package art.arcane.auram.compat.arcane;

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

public final class ArcaneAdaptations {
    private static final Id SKILL = Id.parse(ArcaneProgress.SKILL.toString());

    private ArcaneAdaptations() {}

    public enum Perk {
        SOUL("soulkeeper", "Soulkeeper", "soul_extractor", "soul/sand",
                "Finish extracting a Soul from Soul Sand.", "Completed sand extractions have a %d%% chance to spare extractor wear", 15, 30, 45),
        BLOOD("sanguine_collection", "Sanguine Collection", "mystical_dagger", "blood/tube",
                "Fill a Test Tube with the Mystical Dagger.", "Your dagger captures %d%% more blood in test tubes", 15, 30, 50),
        FUEL("clibano_keeper", "Clibano Keeper", "clibano_core", "clibano/work",
                "Complete an owned Clibano batch or take a real Clibano result.", "New fuel charges in your Clibano last %d%% longer", 15, 30, 50),
        OBELISK("obelisk_attunement", "Obelisk Attunement", "arcane_crystal_block", "obelisk/deposit",
                "Power an owned Hephaestus Forge with an Arcane Crystal Obelisk.", "One extra Aureal on %d of every four pulses to your Forge", 1, 2, 3),
        RITUAL("ritual_reclamation", "Ritual Reclamation", "mundabitur_dust", "ritual/work",
                "Start and complete a real Hephaestus Forge ritual.", "Successful rituals refund %d%% of Aureal paid", 10, 20, 30),
        FLIGHT("aerial_reservoir", "Aerial Reservoir", "orb_of_temporary_flight", "flight/orb",
                "Use an Orb of Temporary Flight.", "Orbs add %d%% more ticks to your native flight timer", 15, 30, 45);

        private final Id id;
        private final String name;
        private final Id item;
        private final String proof;
        private final String description;
        private final String lore;
        private final int[] benefits;

        Perk(String path, String name, String item, String proof, String description, String lore, int... benefits) {
            id = Id.of("auram", "arcane/" + path);
            this.name = name;
            this.item = Id.of(ArcaneProgress.MOD, item);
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
            registrar.adaptation(SKILL, perk.id, () -> new ArcanePerk(perk));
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
        return ArcaneProgress.has(player, perk.proof);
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

    private static final class ArcanePerk extends SimpleAdaptation<RankedConfig> {
        private final Perk perk;

        private ArcanePerk(Perk perk) {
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
