package art.arcane.auram.compat.arcanearchives;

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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.aranaira.arcanearchives.ArcaneArchives;
import com.aranaira.arcanearchives.network.ArchiveDeviceBlockEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class ArchiveAdaptations {
    private static final Id SKILL = Id.parse(ArchiveProgress.SKILL.toString());

    private static final ResourceLocation SLIVER = ArcaneArchives.id("quartz_sliver");
    private static final ResourceLocation DUST = ArcaneArchives.id("radiant_dust");
    private static final ResourceLocation RAW_QUARTZ = ArcaneArchives.id("raw_quartz");

    private ArchiveAdaptations() {}

    public enum Ability {
        RHYTHM("resonant_meter", "Resonant Meter", "radiant_resonator", "resonance",
                "Grow a cluster in your Resonator. While you are online, your active Resonators gain extra growth ticks.",
                2, "+%d extra growth ticks per 10 ticks of continuous operation"),
        BASH("splinter_tray", "Splinter Tray", "quartz_sliver", "bashing",
                "Bash Raw Radiant Quartz against a block until you produce a Sliver. Gather extra Slivers when a crystal shatters.",
                2, "+%d Slivers of Light per shatter"),
        CUT("dust_sieve", "Dust Sieve", "radiant_dust", "cut/radiant_dust",
                "Grind Radiant Dust at a Gem Cutter. Each standard two-dust batch can yield one extra dust.",
                20, "%d%% chance of one extra dust"),
        ROUTING("stacks_runner", "Stacks Runner", "brazier_of_hoarding", "routed",
                "Feed an item through a working Brazier by hand. Successful manual deposits grant a short burst of Speed.",
                2, "%d seconds of Speed I per successful deposit"),
        FLUID("amphora_current", "Amphora Current", "radiant_amphora", "amphora",
                "Transfer a fluid with a linked Amphora. Each successful handheld transfer grants a short breath underwater.",
                5, "%d seconds of Water Breathing per successful transfer");

        final Id id;
        final String name;
        final Id item;
        final String evidence;
        final String description;
        final int percent;
        final String rankText;

        Ability(String path, String name, String item, String evidence, String description, int percent, String rankText) {
            this.id = Id.of("auram", "archival/" + path);
            this.name = name;
            this.item = Id.of("arcanearchives", item);
            this.evidence = evidence;
            this.description = description;
            this.percent = percent;
            this.rankText = rankText;
        }
    }

    static void register(ContentRegistrar registrar) {
        var messages = MessageBundle.builder();
        for (var ability : Ability.values()) {
            String key = "adaptation." + ability.id.path().replace('/', '.');
            messages.message(key + ".name", ability.name);
            messages.message(key + ".description", ability.description);
            registrar.adaptation(SKILL, ability.id, () -> new ArchivalPerk(ability));
        }
        registrar.messages(messages.build());
        registrar.listener(new Unlocks());
    }

    private static int benefit(ServerPlayer player, Ability ability) {
        if (!GameplaySkillXp.eligible(player) || !ArchiveProgress.has(player, ability.evidence)) return 0;
        var profile = AuramAdapt.profile(player);
        if (profile == null || !AuramSkills.permits(profile, SKILL)) return 0;
        return AdaptApi.content().adaptation(ability.id)
                .map(perk -> Math.min(3, perk.getActiveLevel(profile.player())) * ability.percent).orElse(0);
    }

    public static int growthStep(ArchiveDeviceBlockEntity resonator, ServerLevel level) {
        int extraTicks = benefit(ArchiveProgress.owner(resonator), Ability.RHYTHM);
        long phase = Math.floorMod(level.getGameTime() + resonator.getBlockPos().asLong(), 10);
        return phase < extraTicks ? 2 : 1;
    }

    public static ItemStack afterBashing(Player actor, ItemStack output, boolean shattered) {
        if (!(actor instanceof ServerPlayer player) || output.isEmpty()
                || !BuiltInRegistries.ITEM.getKey(output.getItem()).equals(SLIVER)) return output;
        int bonus = benefit(player, Ability.BASH);
        return shattered && bonus > 0
                ? output.copyWithCount((int) Math.min(Integer.MAX_VALUE, (long) output.getCount() + bonus))
                : output;
    }

    static void rewardCut(ServerPlayer player, ItemStack output, Container consumed) {
        if (output.getCount() != 2 || !BuiltInRegistries.ITEM.getKey(output.getItem()).equals(DUST)) return;
        int quartz = 0;
        for (int slot = 0; slot < consumed.getContainerSize(); slot++) {
            var item = consumed.getItem(slot);
            if (item.isEmpty()) continue;
            if (!BuiltInRegistries.ITEM.getKey(item.getItem()).equals(RAW_QUARTZ)) return;
            quartz += item.getCount();
        }
        if (quartz != 1) return;
        int chance = benefit(player, Ability.CUT);
        if (chance > 0 && player.getRandom().nextInt(100) < chance) {
            player.getInventory().placeItemBackInInventory(output.copyWithCount(1));
        }
    }

    static void afterRouting(ServerPlayer player) {
        int seconds = benefit(player, Ability.ROUTING);
        if (seconds > 0) player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, seconds * 20, 0, false, false));
    }

    static void afterTransfer(ServerPlayer player) {
        int seconds = benefit(player, Ability.FLUID);
        if (seconds > 0) player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, seconds * 20, 0, false, false));
    }

    public static final class Unlocks {
        @Handle
        public void beforeLearn(AdaptationLearnEvent event) {
            if (!SKILL.equals(event.skill()) || event.forced() || !(event.player() instanceof ModPlayerRef reference)) return;
            for (var ability : Ability.values()) {
                if (ability.id.equals(event.adaptation()) && !ArchiveProgress.has(reference.handle(), ability.evidence)) {
                    event.setCancelled(true);
                    reference.handle().displayClientMessage(Component.literal(ability.description), true);
                    return;
                }
            }
        }
    }

    private static final class ArchivalPerk extends SimpleAdaptation<RankedConfig> {
        private final Ability ability;

        private ArchivalPerk(Ability ability) {
            super(ability.id);
            this.ability = ability;
            registerConfiguration(RankedConfig.class);
            setIcon(Icon.item(ability.item).sprite(Id.of("auram", "gui/adaptation/" + ability.id.path())));
        }

        @Override
        public void addStats(int level, StatLines lines) {
            lines.addLore(ability.rankText.formatted(Math.max(1, Math.min(level, 3)) * ability.percent));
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
