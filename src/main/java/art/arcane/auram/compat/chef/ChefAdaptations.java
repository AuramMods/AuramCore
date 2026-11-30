package art.arcane.auram.compat.chef;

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

public final class ChefAdaptations {
    private static final Id SKILL = Id.parse(ChefProgress.SKILL.toString());

    private ChefAdaptations() {}

    public enum Perk {
        KNIFE("knife_care", "Knife Care", "iron_knife", "cutting/knife",
                "Complete a real knife recipe on a Cutting Board.", "%d%% chance to save one knife durability on a manual cut", 24, 40, 60),
        POT("stockpot_rhythm", "Stockpot Rhythm", "cooking_pot", "kitchen/pot",
                "Serve or collect a real Cooking Pot meal.", "Attended Cooking Pot recipes take %d%% less time", 16, 28, 40),
        PAN("pan_hand", "Pan Hand", "skillet", "kitchen/pan",
                "Finish cooking a real recipe in a handheld Skillet.", "Handheld Skillet recipes take %d%% less time", 16, 28, 40),
        GARDEN("kitchen_garden", "Kitchen Garden", "tomato", "farm/harvest",
                "Pick a ripe tomato or harvest a mature Farmer’s Delight crop.", "%d%% chance of one extra harvested crop", 20, 36, 52),
        TABLE("sustaining_table", "Sustaining Table", "chicken_soup", "food/effect",
                "Eat a Farmer’s Delight dish that gives Comfort or Nourishment.", "Comfort and Nourishment from eligible dishes last %d%% longer", 20, 36, 52);

        private final Id id;
        private final String name;
        private final Id item;
        private final String proof;
        private final String description;
        private final String lore;
        private final int[] benefits;

        Perk(String path, String name, String item, String proof, String description, String lore, int... benefits) {
            id = Id.of("auram", "chef/" + path);
            this.name = name;
            this.item = Id.of("farmersdelight", item);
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
            registrar.adaptation(SKILL, perk.id, () -> new ChefPerk(perk));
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
        return ChefProgress.has(player, perk.proof);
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

    private static final class ChefPerk extends SimpleAdaptation<RankedConfig> {
        private final Perk perk;

        private ChefPerk(Perk perk) {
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
