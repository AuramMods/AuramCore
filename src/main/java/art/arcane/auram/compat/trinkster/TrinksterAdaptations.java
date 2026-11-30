package art.arcane.auram.compat.trinkster;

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

public final class TrinksterAdaptations {
    private static final Id SKILL = Id.parse(TrinksterProgress.SKILL.toString());

    private TrinksterAdaptations() {}

    public enum Perk {
        ESSENCE("essence_eye", "Essence Eye", "skeleton_essence", "loot/essence",
                "Earn a real Fancy Trinkets essence from your own mob loot.", "%d%% of the original Fancy Trinkets essence roll chance", 116, 130, 144),
        REFORGE("reforge_recovery", "Reforge Recovery", "experience_crafter", "bench/reforge_paid",
                "Complete an Experience Crafter reforge that consumed stored experience.", "Retain %d%% of the reserve consumed on a real reforge", 14, 24, 36),
        WARD("ward_polish", "Ward Polish", "gold_ring", "effects/ward",
                "Use an active Fancy Trinkets ward to reduce real damage.", "%d%% of the remaining damage after a partial Fancy Trinkets ward", 84, 70, 56),
        WARP("warp_attunement", "Warp Attunement", "blue_pearl", "effects/warp",
                "Successfully move using an equipped Fancy Trinkets Warp Pearl.", "%d%% of the native Warp Pearl range", 110, 120, 130),
        GROW("growth_tending", "Growth Tending", "charm1", "effects/growth",
                "Advance a crop through a worn Charm of Growth.", "%d additional samples in the stock Charm of Growth area", 1, 2, 3);

        private final Id id;
        private final String name;
        private final Id item;
        private final String proof;
        private final String description;
        private final String lore;
        private final int[] benefits;

        Perk(String path, String name, String item, String proof, String description, String lore, int... benefits) {
            id = Id.of("auram", "trinkster/" + path);
            this.name = name;
            this.item = Id.of("fancytrinkets", item);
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
            registrar.adaptation(SKILL, perk.id, () -> new TrinksterPerk(perk));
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
        return TrinksterProgress.qualifies(player, perk.proof);
    }

    public static int scale(int value, int percent) {
        if (value <= 0 || percent <= 0) return value;
        return (int) Math.min(Integer.MAX_VALUE, (value * (long) percent + 99) / 100);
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

    private static final class TrinksterPerk extends SimpleAdaptation<RankedConfig> {
        private final Perk perk;

        private TrinksterPerk(Perk perk) {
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
