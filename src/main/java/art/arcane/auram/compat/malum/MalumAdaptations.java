package art.arcane.auram.compat.malum;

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
import com.sammy.malum.registry.common.DamageTypeRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import team.lodestar.lodestone.registry.common.tag.LodestoneDamageTypeTags;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;

public final class MalumAdaptations {
    private static final Id SKILL = Id.parse(MalumProgress.SKILL.toString());

    private MalumAdaptations() {}

    enum Ability {
        REAP("scythecraft", "Scythecraft", "crude_scythe", "reap",
                "Slay a hostile with a Malum scythe. Your scythe blows hit hostile mobs harder.",
                8, "+%d%% Malum scythe damage against hostiles"),
        INFUSE("infusion_rhythm", "Infusion Rhythm", "spirit_altar", "infusion",
                "Complete a hand-fed Spirit Altar recipe. Your own altar batches finish sooner.",
                16, "%d%% shorter hand-fed infusions"),
        FOCUS("steady_focus", "Steady Focus", "spirit_crucible", "focusing",
                "Focus an impetus in a Spirit Crucible you supplied. Your focussing takes less time.",
                14, "%d%% shorter focusing cycles with your impetus"),
        WARD("wardweaver", "Wardweaver", "soul_stained_steel_chestplate", "ward",
                "Let Soul Ward absorb a hit. Your ward recovers more quickly between its pulses.",
                16, "%d%% shorter Soul Ward recovery intervals"),
        ETCH("careful_etching", "Careful Etching", "runic_workbench", "runework",
                "Complete a Runic Workbench recipe. Your successful workbench crafts can spare one secondary ingredient.",
                12, "%d%% chance to save one secondary ingredient"),
        VOID("void_temper", "Void Temper", "malignant_stronghold_chestplate", "well",
                "Complete a Weeping Well exchange. Resist magic while wearing a Malignant Stronghold chestplate.",
                10, "%d%% less magic damage in a Malignant Stronghold chestplate");

        final Id id;
        final String name;
        final Id item;
        final String evidence;
        final String description;
        final int percent;
        final String rankText;

        Ability(String path, String name, String item, String evidence, String description, int percent, String rankText) {
            this.id = Id.of("auram", "malyk/" + path);
            this.name = name;
            this.item = Id.of("malum", item);
            this.evidence = evidence;
            this.description = description;
            this.percent = percent;
            this.rankText = rankText;
        }
    }

    static void install() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, MalumAdaptations::onHurt);
    }

    static void register(ContentRegistrar registrar) {
        var messages = MessageBundle.builder();
        for (var ability : Ability.values()) {
            String key = "adaptation." + ability.id.path().replace('/', '.');
            messages.message(key + ".name", ability.name);
            messages.message(key + ".description", ability.description);
            registrar.adaptation(SKILL, ability.id, () -> new MalykPerk(ability));
        }
        registrar.messages(messages.build());
        registrar.listener(new Unlocks());
    }

    private static int benefit(ServerPlayer player, Ability ability) {
        if (!GameplaySkillXp.eligible(player)
                || !MalumProgress.has(player, ability.evidence)) return 0;
        var profile = AuramAdapt.profile(player);
        if (profile == null || !AuramSkills.permits(profile, SKILL)) return 0;
        return AdaptApi.content().adaptation(ability.id)
                .map(perk -> Math.min(3, perk.getActiveLevel(profile.player())) * ability.percent).orElse(0);
    }

    public static float infusionTime(ServerPlayer player, float ticks) {
        int discount = benefit(player, Ability.INFUSE);
        return discount == 0 ? ticks : Math.max(1, ticks * (1 - discount / 100F));
    }

    public static int focusingTime(ServerPlayer player, int ticks) {
        int discount = benefit(player, Ability.FOCUS);
        return discount == 0 ? ticks : Math.max(1, Math.round(ticks * (1 - discount / 100F)));
    }

    public static float wardRecovery(ServerPlayer player, float ticks) {
        int discount = benefit(player, Ability.WARD);
        return discount == 0 ? ticks : Math.max(1, ticks * (1 - discount / 100F));
    }

    public static int secondaryCost(ServerPlayer player, int cost) {
        int chance = benefit(player, Ability.ETCH);
        return cost > 0 && chance > 0 && player.getRandom().nextInt(100) < chance ? cost - 1 : cost;
    }

    private static void onHurt(LivingHurtEvent event) {
        var source = event.getSource();
        if (event.getEntity() instanceof Enemy && source.getEntity() instanceof ServerPlayer attacker
                && (source.is(DamageTypeRegistry.SCYTHE_MELEE) || source.is(DamageTypeRegistry.SCYTHE_SWEEP))) {
            event.setAmount(event.getAmount() * (1F + benefit(attacker, Ability.REAP) / 100F));
        }
        if (event.getEntity() instanceof ServerPlayer victim && source.is(LodestoneDamageTypeTags.IS_MAGIC)
                && MalumProgress.id("malignant_stronghold_chestplate").equals(
                        BuiltInRegistries.ITEM.getKey(victim.getItemBySlot(EquipmentSlot.CHEST).getItem()))) {
            event.setAmount(event.getAmount() * (1F - benefit(victim, Ability.VOID) / 100F));
        }
    }

    public static final class Unlocks {
        @Handle
        public void beforeLearn(AdaptationLearnEvent event) {
            if (!SKILL.equals(event.skill()) || event.forced() || !(event.player() instanceof ModPlayerRef reference)) return;
            for (var ability : Ability.values()) {
                if (ability.id.equals(event.adaptation()) && !MalumProgress.has(reference.handle(), ability.evidence)) {
                    event.setCancelled(true);
                    reference.handle().displayClientMessage(Component.literal(ability.description), true);
                    return;
                }
            }
        }
    }

    private static final class MalykPerk extends SimpleAdaptation<RankedConfig> {
        private final Ability ability;

        private MalykPerk(Ability ability) {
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
