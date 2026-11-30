package art.arcane.auram.compat.mysticism;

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
import net.minecraft.world.entity.LivingEntity;

public final class MysticismAdaptations {
    private static final Id SKILL = Id.parse(MysticismProgress.SKILL.toString());

    private MysticismAdaptations() {}

    public enum Perk {
        WATER("patient_watering", "Patient Watering", "watering_can", "field/watered",
                "Successfully grow a Mystical crop with a filled Watering Can.",
                "%d ticks between Mystical crop watering pulses", 4, 3, 2),
        SEED("seed_steward", "Seed Steward", "inferium_farmland", "field/seed_soil",
                "Harvest a mature crop from Essence Farmland that allows extra seeds.",
                "+%d percentage points on the existing second-seed roll", 10, 20, 30),
        INFUSE("focused_infusion", "Focused Infusion", "infusion_altar", "altar/seed",
                "Collect a seed from a finished Infusion Altar recipe.",
                "%d work ticks for your Infusion Altar batch", 90, 82, 75),
        SOUL("soul_resonance", "Soul Resonance", "soulium_dagger", "soul/captured",
                "Use a Soulium Dagger to add souls to a Soul Jar.",
                "+%d%% soul capture with a native Soulium Dagger", 20, 40, 60),
        RECYCLE("reprocessor_calibration", "Reprocessor Calibration", "seed_reprocessor", "machine/reprocessed",
                "Take the essence a Seed Reprocessor produced from a seed.",
                "%d%% less energy for your seed reprocessing operation", 20, 36, 50),
        AWAKEN("elemental_conservation", "Elemental Conservation", "essence_vessel", "altar/awakened",
                "Collect a finished product from the Awakening Altar.",
                "Return up to %d%% of the elemental essence spent", 20, 40, 60);

        private final Id id;
        private final String name;
        private final Id item;
        private final String proof;
        private final String description;
        private final String lore;
        private final int[] benefits;

        Perk(String path, String name, String item, String proof, String description, String lore, int... benefits) {
            id = Id.of("auram", "mysticism/" + path);
            this.name = name;
            this.item = Id.of(MysticismProgress.BASE_MOD, item);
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
            registrar.adaptation(SKILL, perk.id, () -> new MysticismPerk(perk));
        }
        registrar.messages(messages.build());
        registrar.listener(new Unlocks());
    }

    public static int benefit(LivingEntity actor, Perk perk) {
        if (!(actor instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)
                || !available(player, perk)) return 0;
        var profile = AuramAdapt.profile(player);
        if (profile == null || !AuramSkills.permits(profile, SKILL)) return 0;
        return AdaptApi.content().adaptation(perk.id)
                .map(adaptation -> perk.atRank(adaptation.getActiveLevel(profile.player()))).orElse(0);
    }

    private static boolean available(ServerPlayer player, Perk perk) {
        return MysticismProgress.has(player, perk.proof);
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

    private static final class MysticismPerk extends SimpleAdaptation<RankedConfig> {
        private final Perk perk;

        private MysticismPerk(Perk perk) {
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
