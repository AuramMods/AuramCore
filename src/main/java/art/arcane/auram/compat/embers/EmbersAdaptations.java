package art.arcane.auram.compat.embers;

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
import com.rekindled.embers.RegistryManager;
import com.rekindled.embers.entity.AncientGolemEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;

public final class EmbersAdaptations {
    private static final Id SKILL = Id.parse(EmbersProgress.SKILL.toString());

    private EmbersAdaptations() {}

    enum Ability {
        WARD("golem_ward", "Golem Ward", "ancient_motive_core", "golem",
                "Defeat an Ancient Golem. Reduce damage from later golem strikes and fireballs.",
                10, "%d%% less Ancient Golem damage"),
        CLOCKWORK("clockwork_economy", "Clockwork Economy", "clockwork_pickaxe", "clockwork",
                "Spend Ember using a powered Clockwork tool. Your Clockwork tools consume less Ember per use.",
                14, "%d%% less Ember spent by Clockwork tools"),
        WEAPON("cinder_economy", "Cinder Economy", "cinder_staff", "weapon",
                "Charge a Cinder Staff or Blazing Ray from stored Ember. Charging costs less afterward.",
                12, "%d%% less Ember spent charging a Cinder Staff or Blazing Ray"),
        EDGE("tyrfing_edge", "Tyrfing Edge", "tyrfing", "tyrfing",
                "Defeat a hostile mob with Tyrfing. Your direct Tyrfing strikes deal more damage to hostiles.",
                8, "+%d%% Tyrfing melee damage to hostile mobs"),
        INSULATION("ashen_insulation", "Ashen Insulation", "ashen_cloak", "alchemy",
                "Retrieve a successful transmutation from an Alchemy Tablet. Wearing an Ashen Cloak then reduces fire damage.",
                10, "%d%% less fire damage while wearing an Ashen Cloak");

        final Id id;
        final String name;
        final Id item;
        final String evidence;
        final String description;
        final int percent;
        final String rankText;

        Ability(String path, String name, String item, String evidence, String description, int percent, String rankText) {
            this.id = Id.of("auram", "pyrosmith/" + path);
            this.name = name;
            this.item = Id.of("embers", item);
            this.evidence = evidence;
            this.description = description;
            this.percent = percent;
            this.rankText = rankText;
        }
    }

    static void install() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, EmbersAdaptations::onHurt);
    }

    static void register(ContentRegistrar registrar) {
        var messages = MessageBundle.builder();
        for (var ability : Ability.values()) {
            String key = "adaptation." + ability.id.path().replace('/', '.');
            messages.message(key + ".name", ability.name);
            messages.message(key + ".description", ability.description);
            registrar.adaptation(SKILL, ability.id, () -> new PyrosmithPerk(ability));
        }
        registrar.messages(messages.build());
        registrar.listener(new Unlocks());
    }

    private static int benefit(ServerPlayer player, Ability ability) {
        if (!EmbersProgress.active(player) || !EmbersProgress.has(player, ability.evidence)) return 0;
        var profile = AuramAdapt.profile(player);
        if (profile == null || !AuramSkills.permits(profile, SKILL)) return 0;
        return AdaptApi.content().adaptation(ability.id)
                .map(perk -> Math.min(3, perk.getActiveLevel(profile.player())) * ability.percent).orElse(0);
    }

    public static double emberCost(ServerPlayer player, double cost, boolean clockwork) {
        return cost * (1.0 - benefit(player, clockwork ? Ability.CLOCKWORK : Ability.WEAPON) / 100.0);
    }

    private static void onHurt(LivingHurtEvent event) {
        var source = event.getSource();
        if (event.getEntity() instanceof ServerPlayer victim) {
            float factor = 1.0F;
            if (source.getEntity() instanceof AncientGolemEntity) {
                factor *= 1.0F - benefit(victim, Ability.WARD) / 100.0F;
            }
            if (source.is(DamageTypeTags.IS_FIRE) && victim.getItemBySlot(EquipmentSlot.CHEST).is(RegistryManager.ASHEN_CLOAK.get())) {
                factor *= 1.0F - benefit(victim, Ability.INSULATION) / 100.0F;
            }
            event.setAmount(event.getAmount() * factor);
        }
        if (source.getDirectEntity() instanceof ServerPlayer attacker && source.is(DamageTypes.PLAYER_ATTACK)
                && event.getEntity() instanceof Enemy && attacker.getMainHandItem().is(RegistryManager.TYRFING.get())) {
            event.setAmount(event.getAmount() * (1.0F + benefit(attacker, Ability.EDGE) / 100.0F));
        }
    }

    public static final class Unlocks {
        @Handle
        public void beforeLearn(AdaptationLearnEvent event) {
            if (!SKILL.equals(event.skill()) || event.forced() || !(event.player() instanceof ModPlayerRef reference)) return;
            for (var ability : Ability.values()) {
                if (ability.id.equals(event.adaptation()) && !EmbersProgress.has(reference.handle(), ability.evidence)) {
                    event.setCancelled(true);
                    reference.handle().displayClientMessage(Component.literal(ability.description), true);
                    return;
                }
            }
        }
    }

    private static final class PyrosmithPerk extends SimpleAdaptation<RankedConfig> {
        private final Ability ability;

        private PyrosmithPerk(Ability ability) {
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
