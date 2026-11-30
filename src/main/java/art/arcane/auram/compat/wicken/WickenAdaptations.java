package art.arcane.auram.compat.wicken;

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

public final class WickenAdaptations {
    private static final Id SKILL = Id.parse(WickenProgress.SKILL.toString());

    private WickenAdaptations() {}

    public enum Perk {
        STIR("stirring_rhythm", "Stirring Rhythm", "mixing_cauldron", "cauldron/batch",
                "Finish a personally loaded Mixing Cauldron batch.", "Active cauldrons stir %d%% faster", 30, 50, 80),
        AIR("airing_rack", "Airing Rack", "herb_drying_rack", "rack/dry",
                "Finish drying an ingredient you hung on the rack.", "Your rack slots dry %d%% sooner", 30, 50, 80),
        GRIND("steady_pestle", "Steady Pestle", "pestle_and_mortar", "mortar/grind",
                "Finish grinding a recipe you loaded into the Pestle and Mortar.", "Your mortar batches grind %d%% sooner", 30, 50, 80),
        DIP("candlecraft", "Candlecraft", "candle_dipper", "dipper/finish",
                "Finish a Candle Dipper recipe you started.", "Your candle dips and repeat drying intervals are %d%% shorter", 30, 50, 80),
        BRUSH("brushkeeper", "Brushkeeper", "moon_dust_brush", "broom/wear",
                "Fly a broom through a brush wear step.", "Your flight brush has a %d%% chance to avoid a wear attempt", 30, 50, 80),
        SAGE("slow_burning_sage", "Slow-Burning Sage", "dried_sage_bundle", "sage/ignite",
                "Light a fueled Sage Burning Plate.", "Your lit Sage Bundles last %d%% longer", 40, 70, 100);

        private final Id id;
        private final String name;
        private final Id item;
        private final String proof;
        private final String description;
        private final String lore;
        private final int[] benefits;

        Perk(String path, String name, String item, String proof, String description, String lore, int... benefits) {
            id = Id.of("auram", "wicken/" + path);
            this.name = name;
            this.item = Id.of("hexerei", item);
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
            registrar.adaptation(SKILL, perk.id, () -> new WickenPerk(perk));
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
        return WickenProgress.has(player, perk.proof);
    }

    public static int shorter(int ticks, int percent) {
        return ticks > 0 && percent > 0 ? Math.max(1, (int) ((ticks * (100L - percent) + 99) / 100)) : ticks;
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

    private static final class WickenPerk extends SimpleAdaptation<RankedConfig> {
        private final Perk perk;

        private WickenPerk(Perk perk) {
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
