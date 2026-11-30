package art.arcane.auram.compat.naturesaura;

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
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class NaturistAdaptations {
    private static final Id SKILL = Id.parse(NaturistProgress.SKILL.toString());

    private NaturistAdaptations() {}

    public enum Perk {
        GRAFT("deft_grafting", "Deft Grafting", "gold_fiber", "gold/harvest",
                "Harvest fully mature Golden Leaves.", "Save Brilliant Fiber on %d%% of real grafts", 20, 40, 60),
        RHYTHM("ritual_rhythm", "Ritual Rhythm", "wood_stand", "ritual/completed",
                "Finish an owned Ritual of the Forest.", "Advance the native ritual by %d progress each pulse", 6, 7, 8),
        INFUSION("measured_infusion", "Measured Infusion", "nature_altar", "infusion/completed",
                "Complete a paid recipe in an owned Natural Altar.", "Save %d%% of each paid altar recipe debit", 10, 20, 30),
        CACHE("cache_conduit", "Cache Conduit", "aura_cache", "storage/charged",
                "Charge a portable container in an owned Altar.", "Transfer up to %d Aura into storage each tick", 1250, 1500, 1750),
        BIRTHING("tender_birthing", "Tender Birthing", "animal_spawner", "devices/birth",
                "Complete a paid native Altar of Birthing spawn.", "Save %d%% of each birthing debit", 10, 20, 30),
        CURRENT("green_current", "Green Current", "rf_converter", "devices/fe_output",
                "Deliver genuine Forge Energy from an owned Energetic Aura Forge.", "Save %d%% of the native Aura generation debit", 10, 20, 30);

        private final Id id;
        private final String name;
        private final Id item;
        private final String proof;
        private final String description;
        private final String lore;
        private final int[] benefits;

        Perk(String path, String name, String item, String proof, String description, String lore, int... benefits) {
            id = Id.of("auram", "naturist/" + path);
            this.name = name;
            this.item = Id.of(NaturistProgress.MOD, item);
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
            registrar.adaptation(SKILL, perk.id, () -> new NaturistPerk(perk));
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

    public static boolean savesCharge(Player player, Perk perk, int charge, RandomSource random) {
        int chance = charge > 0 ? benefit(player, perk) : 0;
        return chance > 0 && random.nextInt(100) < chance;
    }

    public static int cost(BlockEntity device, Perk perk, int nativeCost) {
        int percent = benefit(NaturistProgress.owner(device), perk);
        return nativeCost - (int) ((long) nativeCost * percent / 100);
    }

    private static boolean available(ServerPlayer player, Perk perk) {
        return NaturistProgress.has(player, perk.proof);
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

    private static final class NaturistPerk extends SimpleAdaptation<RankedConfig> {
        private final Perk perk;

        private NaturistPerk(Perk perk) {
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
