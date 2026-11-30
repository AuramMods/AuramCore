package art.arcane.auram.compat.imperium;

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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

public final class AlterationAdaptations {
    private static final Id SKILL = Id.parse(AlterationProgress.SKILL.toString());


    private AlterationAdaptations() {}

    public enum Ability {
        SURVEY("survey_prism", "Survey Prism", "roh_core", "edit/set",
                "Complete a paid Set job. Your new authorized jobs spend less Roh on scanning.",
                16, "%d%% less Roh spent on scanning"),
        PACE("paced_form", "Paced Form", "roh_accelerator", "shape",
                "Finish a Roh shape. Your authorized edits apply faster within the same server tick ceiling.",
                10, "+%d%% applying speed"),
        FIELD("field_hand", "Field Hand", "wand", "farm",
                "Finish a till, sow, reap, or replant job. Field orders grant brief Haste for hands-on follow-up.",
                5, "%d seconds of Haste I per completed field job"),
        ROUTE("line_runner", "Line Runner", "connection_wand", "route",
                "Finish a spline or Connection Wand route. Completed routes grant brief Speed for inspections.",
                3, "%d seconds of Speed I per completed route"),
        SALVAGE("salvage_ledger", "Salvage Ledger", "pod", "pod/decomposed",
                "Decompose an unused Matter Pod. Other pod returns incur a smaller fraction of the configured refund tax.",
                20, "%d%% less of the configured pod refund tax");

        final Id id;
        final String name;
        final Id item;
        final String evidence;
        final String description;
        final int percent;
        final String rankText;

        Ability(String path, String name, String item, String evidence, String description, int percent, String rankText) {
            this.id = Id.of("auram", "alteration/" + path);
            this.name = name;
            this.item = Id.of("imperium", item);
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
            registrar.adaptation(SKILL, ability.id, () -> new AlterationPerk(ability));
        }
        registrar.messages(messages.build());
        registrar.listener(new Unlocks());
    }

    private static int benefit(ServerPlayer player, Ability ability) {
        if (!GameplaySkillXp.eligible(player) || !AlterationProgress.has(player, ability.evidence)) return 0;
        var profile = AuramAdapt.profile(player);
        if (profile == null || !AuramSkills.permits(profile, SKILL)) return 0;
        return AdaptApi.content().adaptation(ability.id)
                .map(perk -> Math.min(3, perk.getActiveLevel(profile.player())) * ability.percent).orElse(0);
    }

    static int benefit(ServerPlayer player, String purpose) {
        return switch (purpose) {
            case "scan" -> benefit(player, Ability.SURVEY);
            case "apply" -> benefit(player, Ability.PACE);
            case "refund_tax" -> benefit(player, Ability.SALVAGE);
            default -> 0;
        };
    }

    static void afterEdit(ServerPlayer player, boolean farm, boolean route) {
        if (farm) {
            int seconds = benefit(player, Ability.FIELD);
            if (seconds > 0) player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, seconds * 20, 0, false, false));
        }
        if (route) {
            int seconds = benefit(player, Ability.ROUTE);
            if (seconds > 0) player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, seconds * 20, 0, false, false));
        }
    }

    public static final class Unlocks {
        @Handle
        public void beforeLearn(AdaptationLearnEvent event) {
            if (!SKILL.equals(event.skill()) || event.forced() || !(event.player() instanceof ModPlayerRef reference)) return;
            for (var ability : Ability.values()) {
                if (ability.id.equals(event.adaptation()) && !AlterationProgress.has(reference.handle(), ability.evidence)) {
                    event.setCancelled(true);
                    reference.handle().displayClientMessage(Component.literal(ability.description), true);
                    return;
                }
            }
        }
    }

    private static final class AlterationPerk extends SimpleAdaptation<RankedConfig> {
        private final Ability ability;

        private AlterationPerk(Ability ability) {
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
