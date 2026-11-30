package art.arcane.auram.compat.arsnouveau;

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
import com.hollingsworth.arsnouveau.api.event.ManaRegenCalcEvent;
import com.hollingsworth.arsnouveau.api.event.MaxManaCalcEvent;
import com.hollingsworth.arsnouveau.api.event.SpellCostCalcEvent;
import com.hollingsworth.arsnouveau.api.event.SpellDamageEvent;
import com.hollingsworth.arsnouveau.common.block.tile.EnchantingApparatusTile;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;

public final class NouveouaAdaptations {
    private static final Id SKILL = Id.parse(NouveauProgress.SKILL.toString());


    private NouveouaAdaptations() {}

    public enum Ability {
        DISCOUNT("economy_of_form", "Economy of Form", "novice_spell_book", "cast",
                "Spend mana casting from a spellbook. Personal spellbooks then spend less mana per spell.",
                10, "%d%% lower spellbook mana cost"),
        RESERVOIR("living_margin", "Living Margin", "glyph_light", "glyph",
                "Memorize a new glyph to increase the capacity of your personal mana pool.",
                15, "+%d maximum mana"),
        DAWN("first_light", "First Light", "ritual_sunrise", "ritual/ritual_sunrise",
                "Complete a Ritual of Sunrise. Your mana then replenishes more quickly.",
                1, "+%d mana per second"),
        ARTIFICE("quickened_ring", "Quickened Ring", "enchanting_apparatus", "apparatus",
                "Finish an Apparatus recipe you started. Later recipes you start finish sooner.",
                16, "%d%% fewer Apparatus crafting ticks"),
        BATTLE("keen_stroke", "Keen Stroke", "glyph_harm", "combat",
                "Land a spellbook hit on a hostile creature. Later spellbook hits deal extra damage to hostile creatures.",
                10, "+%d%% spellbook damage against hostile creatures");

        final Id id;
        final String name;
        final Id item;
        final String evidence;
        final String description;
        final int perRank;
        final String rankText;

        Ability(String path, String name, String item, String evidence, String description, int perRank, String rankText) {
            this.id = Id.of("auram", "nouveoua/" + path);
            this.name = name;
            this.item = Id.of("ars_nouveau", item);
            this.evidence = evidence;
            this.description = description;
            this.perRank = perRank;
            this.rankText = rankText;
        }
    }

    static void register(ContentRegistrar registrar) {
        var messages = MessageBundle.builder();
        for (var ability : Ability.values()) {
            String key = "adaptation." + ability.id.path().replace('/', '.');
            messages.message(key + ".name", ability.name);
            messages.message(key + ".description", ability.description);
            registrar.adaptation(SKILL, ability.id, () -> new NouveouaPerk(ability));
        }
        registrar.messages(messages.build());
        registrar.listener(new Unlocks());
    }

    private static int benefit(ServerPlayer player, Ability ability) {
        if (!GameplaySkillXp.eligible(player) || !NouveauProgress.has(player, ability.evidence)) return 0;
        var profile = AuramAdapt.profile(player);
        if (profile == null || !AuramSkills.permits(profile, SKILL)) return 0;
        return AdaptApi.content().adaptation(ability.id)
                .map(perk -> Math.min(3, perk.getActiveLevel(profile.player())) * ability.perRank).orElse(0);
    }

    static void listen(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, NouveouaAdaptations::discount);
        bus.addListener(NouveouaAdaptations::expandMana);
        bus.addListener(NouveouaAdaptations::regenerate);
        bus.addListener(EventPriority.LOWEST, NouveouaAdaptations::damage);
    }

    private static void discount(SpellCostCalcEvent event) {
        var player = NouveauProgress.bookCaster(event.context);
        int percent = benefit(player, Ability.DISCOUNT);
        if (percent > 0 && event.currentCost > 0) {
            event.currentCost = Math.max(1, event.currentCost - event.currentCost * percent / 100);
        }
    }

    private static void expandMana(MaxManaCalcEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) event.setMax(event.getMax() + benefit(player, Ability.RESERVOIR));
    }

    private static void regenerate(ManaRegenCalcEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) event.setRegen(event.getRegen() + benefit(player, Ability.DAWN));
    }

    private static void damage(SpellDamageEvent.Pre event) {
        if (event.target instanceof Enemy && event.damage > 0) {
            int percent = benefit(NouveauProgress.bookCaster(event.context), Ability.BATTLE);
            event.damage += event.damage * percent / 100;
        }
    }

    public static int apparatusAdvance(ServerPlayer player) {
        return (EnchantingApparatusTile.craftingLength + 1) * benefit(player, Ability.ARTIFICE) / 100;
    }

    public static final class Unlocks {
        @Handle
        public void beforeLearn(AdaptationLearnEvent event) {
            if (!SKILL.equals(event.skill()) || event.forced() || !(event.player() instanceof ModPlayerRef reference)) return;
            for (var ability : Ability.values()) {
                if (ability.id.equals(event.adaptation()) && !NouveauProgress.has(reference.handle(), ability.evidence)) {
                    event.setCancelled(true);
                    reference.handle().displayClientMessage(Component.literal(ability.description), true);
                    return;
                }
            }
        }
    }

    private static final class NouveouaPerk extends SimpleAdaptation<RankedConfig> {
        private final Ability ability;

        private NouveouaPerk(Ability ability) {
            super(ability.id);
            this.ability = ability;
            registerConfiguration(RankedConfig.class);
            setIcon(Icon.item(ability.item).sprite(Id.of("auram", "gui/adaptation/" + ability.id.path())));
        }

        @Override
        public void addStats(int level, StatLines lines) {
            lines.addLore(ability.rankText.formatted(Math.max(1, Math.min(level, 3)) * ability.perRank));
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
