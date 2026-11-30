package art.arcane.auram.compat.bewitchment.progression;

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
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public final class WickedAdaptations {
    private static final Id SKILL = Id.parse(WickedProgress.SKILL.toString());

    private WickedAdaptations() {}

    public enum Perk {
        BARK("bark_reader", "Bark Reader", "athame", "hedge/strip",
                "Strip a suitable log with an Athame. Recover bark more often on future cuts.",
                "+%d percentage points to bark recovery", 16),
        BOTTLE("bottle_keeper", "Bottle Keeper", "aqua_cerate", "brew/bottled",
                "Bottle a real Witch Cauldron brew. Beneficial timed effects last longer in future bottles.",
                "+%d%% duration for beneficial timed brew effects", 16),
        CIRCLE("circle_economy", "Circle Economy", "golden_chalk", "circle/paid",
                "Complete a paid glyph rite. Future rites use less altar energy.",
                "%d%% less ME after the native familiar discount", 16),
        SIGIL("sigil_engraving", "Sigil Engraving", "sentinel_sigil", "ward/sigil",
                "Apply a native Sigil. Your newly placed finite sigils last for more uses.",
                "+%d%% finite uses when applying a Sigil", 20),
        OMEN("quick_omen", "Quick Omen", "crystal_ball", "signs/fortune",
                "Receive an actual Crystal Ball fortune. Future fortunes arrive sooner.",
                "%d%% shorter waiting time for a fortune", 20),
        INCENSE("long_incense", "Long Incense", "brazier", "signs/incense",
                "Wake with a native incense effect. Future incense effects last longer.",
                "+%d%% duration for incense received during sleep", 16),
        PACT("lasting_pact", "Lasting Pact", "demonic_contract", "demon/contract",
                "Sign a valid demon contract. Future bargains last longer.",
                "+%d%% duration for both sides of a signed bargain", 20);

        final Id id;
        final String name;
        final Id item;
        final String proof;
        final String description;
        final String lore;
        final int step;

        Perk(String nameId, String name, String item, String proof, String description, String lore, int step) {
            id = Id.of("auram", "wicked/" + nameId);
            this.name = name;
            this.item = Id.of("bewitchment", item);
            this.proof = proof;
            this.description = description;
            this.lore = lore;
            this.step = step;
        }
    }

    static void register(ContentRegistrar registrar) {
        var messages = MessageBundle.builder();
        for (Perk perk : Perk.values()) {
            String key = "adaptation." + perk.id.path().replace('/', '.');
            messages.message(key + ".name", perk.name);
            messages.message(key + ".description", perk.description);
            registrar.adaptation(SKILL, perk.id, () -> new WickedPerk(perk));
        }
        registrar.messages(messages.build());
        registrar.listener(new Unlocks());
    }

    private static int benefit(LivingEntity actor, Perk perk) {
        if (!(actor instanceof ServerPlayer player) || !WickedProgress.isWorker(player) || !WickedProgress.has(player, perk.proof)) return 0;
        var profile = AuramAdapt.profile(player);
        if (profile == null || !AuramSkills.permits(profile, SKILL)) return 0;
        return AdaptApi.content().adaptation(perk.id)
                .map(adaptation -> Math.min(3, adaptation.getActiveLevel(profile.player())) * perk.step).orElse(0);
    }

    public static float barkChance(LivingEntity player, float nativeChance) {
        return Math.min(1, nativeChance + benefit(player, Perk.BARK) / 100f);
    }

    public static int addedDuration(LivingEntity player, Perk perk, int duration) {
        if (duration <= 0) return duration;
        return (int) Math.min(Integer.MAX_VALUE, duration + (long) duration * benefit(player, perk) / 100);
    }

    public static int reducedCost(LivingEntity player, int amount) {
        if (amount <= 0) return amount;
        return Math.max(1, amount - (int) ((long) amount * benefit(player, Perk.CIRCLE) / 100));
    }

    public static int reducedWait(LivingEntity player, int delay) {
        return delay - (int) ((long) delay * benefit(player, Perk.OMEN) / 100);
    }

    public static void preservePositiveBrew(LivingEntity player, ItemStack bottle) {
        int percent = benefit(player, Perk.BOTTLE);
        if (percent == 0 || !WickedProgress.isBrew(bottle)) return;
        // Update only duration on the native serialized effects. Amplifiers, potion order, and special tags survive.
        var effects = bottle.getTag().getList("CustomPotionEffects", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int index = 0; index < effects.size(); index++) {
            var tag = effects.getCompound(index);
            var effect = MobEffectInstance.load(tag);
            if (effect == null || !effect.getEffect().isBeneficial() || effect.getEffect().isInstantenous()
                    || effect.getDuration() <= 0) continue;
            int duration = effect.getDuration();
            tag.putInt("Duration", (int) Math.min(Integer.MAX_VALUE, duration + (long) duration * percent / 100));
        }
    }

    public static final class Unlocks {
        @Handle
        public void onLearn(AdaptationLearnEvent event) {
            if (!SKILL.equals(event.skill()) || event.forced()
                    || !(event.player() instanceof ModPlayerRef reference)) return;
            for (Perk perk : Perk.values()) {
                if (!perk.id.equals(event.adaptation())) continue;
                if (!WickedProgress.has(reference.handle(), perk.proof)) {
                    event.setCancelled(true);
                    reference.handle().displayClientMessage(Component.literal(perk.description), true);
                }
                return;
            }
        }
    }

    private static final class WickedPerk extends SimpleAdaptation<RankedConfig> {
        private final Perk perk;

        private WickedPerk(Perk perk) {
            super(perk.id);
            this.perk = perk;
            registerConfiguration(RankedConfig.class);
            setIcon(Icon.item(perk.item).sprite(Id.of("auram", "gui/adaptation/" + perk.id.path())));
        }

        @Override
        public void addStats(int level, StatLines lines) {
            lines.addLore(perk.lore.formatted(Math.max(1, Math.min(level, 3)) * perk.step));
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
