package art.arcane.auram.compat.drugs;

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

public final class DrugsAdaptations {
    private static final Id SKILL = Id.parse(DrugsProgress.SKILL.toString());

    private DrugsAdaptations() {}

    public enum Perk {
        SHEARING("careful_shearing", "Careful Shearing", "agave_leaf", "harvest/agave",
                "Shear a grown Agave and remove a growth stage.", "Recover an extra leaf on %d%% of paid Agave harvests", 40, 80, 100),
        DRYING("dry_bench", "Dry Bench", "drying_table", "dry/finished",
                "Take a finished batch from a Drying Table by hand.", "Collect %d more ordinary XP per three hand-dried items", 1, 2, 3),
        FERMENT("open_vat", "Open Vat", "mash_tub", "process/ferment",
                "Finish a fermentation stage in your supplied Mash Tub.", "Fermentation stages take %d%% less time", 20, 40, 60),
        MATURE("cellar_keeper", "Cellar Keeper", "oak_barrel", "process/mature",
                "Finish a maturation stage in your supplied Barrel.", "Maturation stages take %d%% less time", 20, 40, 60),
        DISTILL("heat_control", "Heat Control", "distillery", "process/distill",
                "Finish distilling a stage in your supplied Distillery.", "Distillation stages take %d%% less time after heat", 16, 32, 48),
        RIFT("glass_anchor", "Glass Anchor", "rift_jar", "rift/capture",
                "Operate a Rift Jar that takes reserve from a living Reality Rift.", "Collect living rift reserve %d%% faster", 20, 40, 60);

        private final Id id;
        private final String name;
        private final Id item;
        private final String proof;
        private final String description;
        private final String lore;
        private final int[] benefits;

        Perk(String path, String name, String item, String proof, String description, String lore, int... benefits) {
            id = Id.of("auram", "drugs/" + path);
            this.name = name;
            this.item = Id.of(DrugsProgress.MOD, item);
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
            registrar.adaptation(SKILL, perk.id, () -> new DrugsPerk(perk));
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
        return DrugsProgress.has(player, perk.proof);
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

    private static final class DrugsPerk extends SimpleAdaptation<RankedConfig> {
        private final Perk perk;

        private DrugsPerk(Perk perk) {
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
