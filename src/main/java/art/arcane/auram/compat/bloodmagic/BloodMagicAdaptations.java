package art.arcane.auram.compat.bloodmagic;

import art.arcane.adapt.api.AdaptApi;
import art.arcane.adapt.api.addon.ContentRegistrar;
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
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import wayoftime.bloodmagic.common.item.ItemSigil;
import wayoftime.bloodmagic.common.item.soul.ItemSentientSword;
import wayoftime.bloodmagic.common.tile.TileAlchemyTable;
import wayoftime.bloodmagic.core.data.SoulTicket;
import wayoftime.bloodmagic.event.LivingEquipmentEvent;
import wayoftime.bloodmagic.event.SoulNetworkEvent;

public final class BloodMagicAdaptations {
    private static final Id SKILL = Id.parse(BloodMagicProgress.SKILL.toString());

    private BloodMagicAdaptations() {}

    enum Ability {
        YIELD("crimson_yield", "Crimson Yield", "sacrificialdagger", "offering",
                "Fill an altar with your own Sacrificial Knife to unlock this. Your offerings yield more Life Essence.",
                20, "+%d%% Life Essence from your own offerings"),
        LAB("swift_brewing", "Swift Brewing", "alchemytable", "alchemy",
                "Finish a recipe using your bound orb. Your funded Alchemy Table recipes and flasks finish faster.",
                16, "%d%% shorter Alchemy Table crafts"),
        SIGILS("sigil_frugality", "Sigil Frugality", "divinationsigil", "array",
                "Complete an Alchemy Array. Pay less when a sigil uses your own Soul Network.",
                10, "%d%% lower own-network sigil cost"),
        EDGE("sentient_edge", "Sentient Edge", "soulsword", "sentient_kill",
                "Defeat a hostile mob with a Sentient Sword. Your Sentient Sword strikes hit hostile mobs harder.",
                8, "+%d%% Sentient Sword damage against hostile mobs"),
        LIVING("living_study", "Living Study", "livingplate", "living_trained",
                "Train Living Armour firsthand. Its upgrades learn faster from your actions.",
                20, "+%d%% Living Armour training experience"),
        WARD("realm_ward", "Realm Ward", "minekey", "realm_combat",
                "Defeat a hostile mob in the Demon Realm. Resist damage from its hostile mobs on later expeditions.",
                10, "%d%% less damage from hostile mobs in the Demon Realm");

        final Id id;
        final String name;
        final Id icon;
        final String evidence;
        final String description;
        final int percent;
        final String rankText;

        Ability(String path, String name, String icon, String evidence, String description, int percent, String rankText) {
            this.id = Id.of("auram", "demonic/" + path);
            this.name = name;
            this.icon = Id.of("bloodmagic", icon);
            this.evidence = evidence;
            this.description = description;
            this.percent = percent;
            this.rankText = rankText;
        }
    }

    static void install() {
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST, BloodMagicAdaptations::onSigilCost);
        bus.addListener(EventPriority.LOWEST, BloodMagicAdaptations::onLivingTraining);
        bus.addListener(EventPriority.LOWEST, BloodMagicAdaptations::onHurt);
    }

    static void register(ContentRegistrar registrar) {
        var messages = MessageBundle.builder();
        for (var ability : Ability.values()) {
            String key = "adaptation." + ability.id.path().replace('/', '.');
            messages.message(key + ".name", ability.name);
            messages.message(key + ".description", ability.description);
            registrar.adaptation(SKILL, ability.id, () -> new DemonicPerk(ability));
        }
        registrar.messages(messages.build());
        registrar.listener(new Unlocks());
    }

    private static int benefit(ServerPlayer player, Ability ability) {
        if (!GameplaySkillXp.eligible(player) || !BloodMagicProgress.has(player, ability.evidence)) return 0;
        var profile = AuramAdapt.profile(player);
        if (profile == null || !AuramSkills.permits(profile, SKILL)) return 0;
        return AdaptApi.content().adaptation(ability.id)
                .map(perk -> Math.min(3, perk.getActiveLevel(profile.player())) * ability.percent).orElse(0);
    }

    public static int offering(ServerPlayer actor, int amount) {
        if (amount <= 0) return amount;
        return (int) Math.min(Integer.MAX_VALUE, amount + (long) amount * benefit(actor, Ability.YIELD) / 100);
    }

    public static int brewingTicks(TileAlchemyTable table, int ticks) {
        if (ticks <= 1) return ticks;
        int reduction = benefit(BloodMagicProgress.alchemist(table), Ability.LAB);
        return Math.max(1, ticks - (int) ((long) ticks * reduction / 100));
    }

    private static void onSigilCost(SoulNetworkEvent.Syphon.User event) {
        if (!(event.getUser() instanceof ServerPlayer player)
                || !player.getUUID().equals(event.getNetwork().getPlayerId())) return;
        int reduction = benefit(player, Ability.SIGILS);
        if (reduction == 0) return;
        var ticket = event.getTicket();
        if (ticket.getAmount() <= 0) return;
        String label = ticket.getDescription().getString();
        if (!label.startsWith("item|bloodmagic:")) return;
        int end = label.indexOf('|', 5);
        if (end < 0) end = label.length();
        var key = ResourceLocation.tryParse(label.substring(5, end));
        if (key != null && BuiltInRegistries.ITEM.get(key) instanceof ItemSigil) {
            int amount = ticket.getAmount();
            event.setTicket(new SoulTicket(ticket.getDescription(), amount - (int) ((long) amount * reduction / 100)));
        }
    }

    private static void onLivingTraining(LivingEquipmentEvent.GainExperience event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || event.getExperience() <= 0
                || !GameplaySkillXp.eligible(player) || !BloodMagicProgress.discovered(player)) return;
        BloodMagicProgress.trainedArmour(player);
        event.setExperience(event.getExperience() * (1.0 + benefit(player, Ability.LIVING) / 100.0));
    }

    private static void onHurt(LivingHurtEvent event) {
        if (event.getSource().getDirectEntity() instanceof ServerPlayer player
                && player.getMainHandItem().getItem() instanceof ItemSentientSword
                && BloodMagicProgress.hostile(event.getEntity())) {
            event.setAmount(event.getAmount() * (1.0F + benefit(player, Ability.EDGE) / 100.0F));
        }
        if (event.getEntity() instanceof ServerPlayer victim && BloodMagicProgress.inDungeon(victim)
                && event.getSource().getEntity() instanceof net.minecraft.world.entity.LivingEntity source
                && BloodMagicProgress.hostile(source)) {
            event.setAmount(event.getAmount() * (1.0F - benefit(victim, Ability.WARD) / 100.0F));
        }
    }

    public static final class Unlocks {
        @Handle
        public void beforeLearn(AdaptationLearnEvent event) {
            if (!SKILL.equals(event.skill()) || event.forced() || !(event.player() instanceof ModPlayerRef reference)) return;
            for (var ability : Ability.values()) {
                if (ability.id.equals(event.adaptation()) && !BloodMagicProgress.has(reference.handle(), ability.evidence)) {
                    event.setCancelled(true);
                    reference.handle().displayClientMessage(Component.literal(ability.description), true);
                    return;
                }
            }
        }
    }

    private static final class DemonicPerk extends SimpleAdaptation<RankedConfig> {
        private final Ability ability;

        private DemonicPerk(Ability ability) {
            super(ability.id);
            this.ability = ability;
            registerConfiguration(RankedConfig.class);
            setIcon(ability.icon);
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
