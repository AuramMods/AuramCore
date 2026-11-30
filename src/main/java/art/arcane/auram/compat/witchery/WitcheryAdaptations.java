package art.arcane.auram.compat.witchery;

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

public final class WitcheryAdaptations {
    private static final Id SKILL = Id.parse(WitcheryProgress.SKILL.toString());

    private WitcheryAdaptations() {}

    public enum Perk {
        HEDGE("hedge_harvester", "Hedge Harvester", "boline", "field/boline_cut",
                "Make a successful harvest with a Boline.", "%d%% chance to spare Boline wear when cutting"),
        KETTLE("kettle_craft", "Kettle Craft", "kettle", "workshop/kettle",
                "Bottle a finished recipe from a Kettle.", "%d%% chance to draw an extra serving from eligible recipes"),
        CAULDRON("measured_cauldron", "Measured Cauldron", "cauldronbook", "workshop/custom_brew",
                "Bottle a custom Cauldron brew.", "Spend up to %d%% less altar power to bottle a custom brew"),
        HAND("reservoir_hand", "Reservoir Hand", "witchhand", "field/infusion_cast",
                "Spend charge on a Witchery infusion power.", "Save up to %d%% of infusion charge spent on a power"),
        VAMPIRE("thrifty_night", "Thrifty Night", "vampirebook", "vampire/4",
                "Reach vampire rank four.", "Spend %d%% less blood for Mesmerize and Speed"),
        MOON("moonkeeper", "Moonkeeper", "mooncharm", "field/moon_charm",
                "Change form using a Moon Charm.", "%d%% chance to spare wear when a Moon Charm shifts you");

        private final Id id;
        private final Id item;
        private final String name;
        private final String proof;
        private final String description;
        private final String rankDescription;

        Perk(String path, String name, String item, String proof, String description, String rankDescription) {
            id = Id.of("auram", "witchery/" + path);
            this.item = Id.of(WitcheryProgress.MOD, item);
            this.name = name;
            this.proof = proof;
            this.description = description;
            this.rankDescription = rankDescription;
        }
    }

    static void register(ContentRegistrar registrar) {
        var messages = MessageBundle.builder();
        for (Perk perk : Perk.values()) {
            String key = "adaptation." + perk.id.path().replace('/', '.');
            messages.message(key + ".name", perk.name);
            messages.message(key + ".description", perk.description);
            registrar.adaptation(SKILL, perk.id, () -> new WitcheryPerk(perk));
        }
        registrar.messages(messages.build());
        registrar.listener(new Unlocks());
    }

    private static int percent(int rank) {
        return Math.max(0, Math.min(rank, 3)) * 20;
    }

    private static int benefit(Player actor, Perk perk) {
        if (!(actor instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)
                || !WitcheryProgress.has(player, perk.proof)) return 0;
        var profile = AuramAdapt.profile(player);
        if (profile == null || !AuramSkills.permits(profile, SKILL)) return 0;
        return AdaptApi.content().adaptation(perk.id)
                .map(adaptation -> percent(adaptation.getActiveLevel(profile.player()))).orElse(0);
    }

    public static boolean chance(Player player, Perk perk) {
        int chance = benefit(player, perk);
        return chance > 0 && player.getRandom().nextInt(100) < chance;
    }

    public static int reduced(Player player, Perk perk, int stock) {
        if (stock <= 1) return stock;
        int percent = benefit(player, perk);
        if (percent == 0) return stock;
        long scaled = (long) stock * percent;
        int saved = (int) (scaled / 100);
        int remainder = (int) (scaled % 100);
        if (remainder > 0 && player.getRandom().nextInt(100) < remainder) saved++;
        return Math.max(1, stock - saved);
    }

    public static final class Unlocks {
        @Handle
        public void onLearn(AdaptationLearnEvent event) {
            if (!SKILL.equals(event.skill()) || event.forced() || !(event.player() instanceof ModPlayerRef reference)) return;
            for (Perk perk : Perk.values()) {
                if (!perk.id.equals(event.adaptation())) continue;
                if (!WitcheryProgress.has(reference.handle(), perk.proof)) {
                    event.setCancelled(true);
                    reference.handle().displayClientMessage(Component.literal(perk.description), true);
                }
                return;
            }
        }
    }

    private static final class WitcheryPerk extends SimpleAdaptation<RankedConfig> {
        private final Perk perk;

        private WitcheryPerk(Perk perk) {
            super(perk.id);
            this.perk = perk;
            registerConfiguration(RankedConfig.class);
            setIcon(Icon.item(perk.item).sprite(Id.of("auram", "gui/adaptation/" + perk.id.path())));
        }

        @Override
        public void addStats(int level, StatLines lines) {
            lines.addLore(perk.rankDescription.formatted(percent(Math.max(level, 1))));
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
