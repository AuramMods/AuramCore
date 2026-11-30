package art.arcane.auram.compat.ars;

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
import com.github.minecraftschurlimods.arsmagicalegacy.common.init.AMMobEffects;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;

public final class ArsAdaptations {
    private static final Id SKILL = Id.parse(ArsProgress.SKILL.toString());

    private ArsAdaptations() {}

    public enum Ability {
        MANA("mana_discipline", "Mana Discipline", "mana_cake", "cast",
                "Complete a paid spell cast. Your natural mana recovery is quicker.",
                10, "+%d%% natural mana recovery"),
        COOL("cool_casting", "Cool Casting", "mana_martini", "native_level_10",
                "Reach native magic level 10. Your natural Burnout recovery quickens.",
                16, "+%d%% natural Burnout recovery"),
        AIM("true_aim", "True Aim", "yellow_rune", "projectile_hit",
                "Land a component through a Legacy spell projectile. Your spell projectiles travel faster.",
                16, "+%d%% spell projectile speed"),
        HEAL("restorative_weave", "Restorative Weave", "pink_rune", "effect/heal",
                "Restore missing health with Heal. Your Heal spell restores more health.",
                10, "+%d%% health restored by Heal"),
        WARD("aegis_layer", "Aegis Layer", "mage_chestplate", "effect/shield",
                "Activate the Shield component. While that effect is active on you, incoming damage is reduced.",
                8, "%d%% less incoming damage while under Legacy's Shield effect"),
        GUARDIAN("elemental_instinct", "Elemental Instinct", "crystal_wrench", "guardian",
                "Defeat a true Guardian. Your Legacy damage components hit Guardians harder.",
                10, "+%d%% Legacy damage on Guardians");

        final Id id;
        final String name;
        final Id item;
        final String evidence;
        final String description;
        final int percent;
        final String rankText;

        Ability(String path, String name, String item, String evidence, String description, int percent, String rankText) {
            this.id = Id.of("auram", "archmage/" + path);
            this.name = name;
            this.item = Id.of("arsmagicalegacy", item);
            this.evidence = evidence;
            this.description = description;
            this.percent = percent;
            this.rankText = rankText;
        }
    }

    static void install() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, ArsAdaptations::onHurt);
    }

    static void register(ContentRegistrar registrar) {
        var messages = MessageBundle.builder();
        for (var ability : Ability.values()) {
            String key = "adaptation." + ability.id.path().replace('/', '.');
            messages.message(key + ".name", ability.name);
            messages.message(key + ".description", ability.description);
            registrar.adaptation(SKILL, ability.id, () -> new ArchmagePerk(ability));
        }
        registrar.messages(messages.build());
        registrar.listener(new Unlocks());
    }

    private static int benefit(LivingEntity actor, Ability ability) {
        if (!(actor instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return 0;
        var profile = AuramAdapt.profile(player);
        if (profile == null || !AuramSkills.permits(profile, SKILL)) return 0;
        return AdaptApi.content().adaptation(ability.id)
                .map(perk -> Math.min(3, perk.getActiveLevel(profile.player())) * ability.percent).orElse(0);
    }

    public static float amplify(LivingEntity player, Ability ability, float nativeValue) {
        return nativeValue * (1F + benefit(player, ability) / 100F);
    }

    public static float guardianDamage(LivingEntity caster, LivingEntity target, float amount) {
        return ArsProgress.guardian(target) == null ? amount : amplify(caster, Ability.GUARDIAN, amount);
    }

    private static void onHurt(LivingHurtEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.hasEffect(AMMobEffects.SHIELD.get())
                && !event.getSource().is(DamageTypeTags.BYPASSES_EFFECTS)) {
            event.setAmount(event.getAmount() * (1F - benefit(player, Ability.WARD) / 100F));
        }
    }

    public static final class Unlocks {
        @Handle
        public void beforeLearn(AdaptationLearnEvent event) {
            if (!SKILL.equals(event.skill()) || event.forced() || !(event.player() instanceof ModPlayerRef reference)) return;
            for (var ability : Ability.values()) {
                if (ability.id.equals(event.adaptation()) && !ArsProgress.evidence(reference.handle(), ability.evidence)) {
                    event.setCancelled(true);
                    reference.handle().displayClientMessage(Component.literal(ability.description), true);
                    return;
                }
            }
        }
    }

    private static final class ArchmagePerk extends SimpleAdaptation<RankedConfig> {
        private final Ability ability;

        private ArchmagePerk(Ability ability) {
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
