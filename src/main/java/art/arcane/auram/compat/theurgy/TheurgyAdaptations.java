package art.arcane.auram.compat.theurgy;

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

public final class TheurgyAdaptations {
    private static final Id SKILL = Id.parse(TheurgyProgress.SKILL.toString());

    private TheurgyAdaptations() {}

    public enum Perk {
        DOWSING("steady_dowsing", "Steady Dowsing", "divination_rod_t1", "rod/scan",
                "Complete a charged survey with a Divination Rod.", "Spare rod wear on %d%% of charged surveys"),
        EMBERS("banked_embers", "Banked Embers", "pyromantic_brazier", "heat/brazier",
                "Consume valid fuel in a Brazier you placed.", "Get %d%% more burn ticks from accepted Brazier fuel"),
        SOLVENT("solvent_steward", "Solvent Steward", "sal_ammoniac_crystal", "apparatus/liquefaction_cauldron",
                "Complete a paid batch in a Liquefaction Cauldron you placed.", "Spend %d%% less solvent per paid Cauldron batch"),
        VATS("measured_vats", "Measured Vats", "fermentation_vat", "apparatus/fermentation_vat",
                "Complete a paid Fermentation or Digestion batch in a Vat you placed.", "Spend %d%% less fluid per paid Vat batch"),
        FLUX("flux_economy", "Flux Economy", "mercury_catalyst", "apparatus/sulfuric_flux_emitter",
                "Produce an actual result in a Reformation Array you placed.", "Spend %d%% less Mercury Flux per paid Array batch"),
        RECOMBINATION("patient_recombination", "Patient Recombination", "incubator", "apparatus/incubator",
                "Complete a paid batch in an Incubator you placed.", "Complete Incubator batches with %d%% fewer work ticks");

        private final Id id;
        private final String name;
        private final Id item;
        private final String proof;
        private final String description;
        private final String lore;

        Perk(String path, String name, String item, String proof, String description, String lore) {
            id = Id.of("auram", "theurgy/" + path);
            this.name = name;
            this.item = Id.parse(TheurgyProgress.id(item).toString());
            this.proof = proof;
            this.description = description;
            this.lore = lore;
        }

        private int atRank(int rank) {
            return 20 * Math.max(0, Math.min(rank, 3));
        }
    }

    static void register(ContentRegistrar registrar) {
        var messages = MessageBundle.builder();
        for (Perk perk : Perk.values()) {
            String key = "adaptation." + perk.id.path().replace('/', '.');
            messages.message(key + ".name", perk.name);
            messages.message(key + ".description", perk.description);
            registrar.adaptation(SKILL, perk.id, () -> new TheurgyPerk(perk));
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
        return TheurgyProgress.has(player, perk.proof)
                || (perk == Perk.VATS && TheurgyProgress.has(player, "apparatus/digestion_vat"));
    }

    public static int reduce(int amount, int percent) {
        return amount > 0 && percent > 0 ? Math.max(1, amount - (int) ((long) amount * percent / 100)) : amount;
    }

    public static int increase(int amount, int percent) {
        return amount > 0 && percent > 0 ? (int) Math.min(Integer.MAX_VALUE, amount + (long) amount * percent / 100) : amount;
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

    private static final class TheurgyPerk extends SimpleAdaptation<RankedConfig> {
        private final Perk perk;

        private TheurgyPerk(Perk perk) {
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
