package art.arcane.auram.compat.butchery;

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

public final class ButcherAdaptations {
    private static final Id SKILL = Id.parse(ButcherProgress.SKILL.toString());

    private ButcherAdaptations() {}

    public enum Perk {
        CURE("careful_curing", "Careful Curing", "skin_rack", "rack/leather",
                "Collect leather from a cured hide. Your next salted and wetted hide cures sooner.",
                "%d%% shorter Skin Rack cure", 10, 18, 25),
        GRINDER("steady_crank", "Steady Crank", "meat_grinder", "grinder/output",
                "Take a finished Meat Grinder product. Future batches finish sooner while you work at the grinder.",
                "%d%% shorter active Meat Grinder processing", 10, 18, 25),
        BASIN("salt_keeper", "Salt Keeper", "basin", "basin/salt",
                "Collect evaporated salt from a Basin. Basins you fill evaporate in shorter steps.",
                "%d%% shorter Basin evaporation intervals", 10, 18, 25),
        HEAT("even_heat", "Even Heat", "wooden_spit_rotisserie", "spit/cooked",
                "Take cooked cuts from a pig roasting on a spit. Future cooked cuts keep longer before burning.",
                "%d%% longer to collect cooked rotisserie cuts", 15, 30, 45),
        CLEANUP("careful_cleanup", "Careful Cleanup", "rag", "work/clean",
                "Clean workshop blood with a Rag or Sponge. You sometimes retain its wetness charge.",
                "%d%% chance to retain one wetness charge", 10, 20, 30);

        private final Id id;
        private final String name;
        private final Id item;
        private final String proof;
        private final String description;
        private final String lore;
        private final int[] benefits;

        Perk(String path, String name, String item, String proof, String description, String lore, int... benefits) {
            id = Id.of("auram", "butcher/" + path);
            this.name = name;
            this.item = Id.of("butchery", item);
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
            registrar.adaptation(SKILL, perk.id, () -> new ButcherPerk(perk));
        }
        registrar.messages(messages.build());
        registrar.listener(new Unlocks());
    }

    public static int benefit(LivingEntity actor, Perk perk) {
        if (!(actor instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)
                || !ButcherProgress.has(player, perk.proof)) return 0;
        var profile = AuramAdapt.profile(player);
        if (profile == null || !AuramSkills.permits(profile, SKILL)) return 0;
        return AdaptApi.content().adaptation(perk.id)
                .map(adaptation -> perk.atRank(adaptation.getActiveLevel(profile.player()))).orElse(0);
    }

    public static long reduced(long original, int percent) {
        return original <= 0 || percent <= 0 ? original
                : Math.max(1L, original - (original / 100 * percent + original % 100 * percent / 100));
    }

    public static final class Unlocks {
        @Handle
        public void onLearn(AdaptationLearnEvent event) {
            if (!SKILL.equals(event.skill()) || event.forced()
                    || !(event.player() instanceof ModPlayerRef reference)) return;
            for (Perk perk : Perk.values()) {
                if (!perk.id.equals(event.adaptation())) continue;
                if (!ButcherProgress.has(reference.handle(), perk.proof)) {
                    event.setCancelled(true);
                    reference.handle().displayClientMessage(Component.literal(perk.description), true);
                }
                return;
            }
        }
    }

    private static final class ButcherPerk extends SimpleAdaptation<RankedConfig> {
        private final Perk perk;

        private ButcherPerk(Perk perk) {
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
