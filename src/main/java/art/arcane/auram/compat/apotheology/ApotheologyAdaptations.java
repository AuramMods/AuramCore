package art.arcane.auram.compat.apotheology;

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
import dev.shadowsoffire.apotheosis.adventure.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.adventure.affix.salvaging.SalvagingMenu;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Set;

public final class ApotheologyAdaptations {
    private static final Id SKILL = Id.parse(ApotheologyProgress.SKILL.toString());
    private static final Set<String> FLETCHED = Set.of("obsidian_arrow", "broadhead_arrow");

    private ApotheologyAdaptations() {}

    private enum Perk {
        INSCRIPTION("economical_inscription", "Economical Inscription", "infused_hellshelf", "work/enchant",
                "Pay for your first enchant at an Apotheosis table. Later enchants cost fewer XP points.",
                "%d%% fewer XP points spent on a paid enchant", 10),
        SALVAGE("reclaimers_eye", "Reclaimer’s Eye", "gem_dust", "work/reclaim",
                "Recover rarity material at a Salvaging Table. Some damaged gear can yield one more matching material.",
                "%d%% chance for one additional rarity material, up to the intact yield", 30),
        CUT("gemcutters_hand", "Gemcutter’s Hand", "gem_cutting_table", "work/cut",
                "Complete a cut in a Gem Cutting Table. Later cuts return some spent Gem Dust.",
                "Return up to %d Gem Dust per paid cut", 1),
        SPAWNER("spawner_handling", "Spawner Handling", "sigil_of_unnaming", "spawner/harvest",
                "Retrieve a spawner with Silk Touch. Reduce the extra wear when you move another.",
                "%d%% less extra tool damage when retrieving a spawner", 20),
        CHARM("measured_draught", "Measured Draught", "potion_charm", "charm/use",
                "Receive a real effect from a Potion Charm. Some later refreshes consume no charge.",
                "%d%% chance to save durability on a successful charm refresh", 20),
        ARROWS("fletchers_batch", "Fletcher’s Batch", "obsidian_arrow", "village/fletch",
                "Take a paid Fletching result. Make more standard, Broadhead, or Obsidian Arrows from each batch.",
                "%d extra arrows per matching Fletching recipe", 1);

        final Id id;
        final String name;
        final Id icon;
        final String proof;
        final String description;
        final String rankText;
        final int amount;

        Perk(String path, String name, String icon, String proof, String description, String rankText, int amount) {
            this.id = Id.of("auram", "apotheology/" + path);
            this.name = name;
            this.icon = Id.of("apotheosis", icon);
            this.proof = proof;
            this.description = description;
            this.rankText = rankText;
            this.amount = amount;
        }
    }

    static void register(ContentRegistrar registrar) {
        var messages = MessageBundle.builder();
        for (Perk perk : Perk.values()) {
            String key = "adaptation." + perk.id.path().replace('/', '.');
            messages.message(key + ".name", perk.name);
            messages.message(key + ".description", perk.description);
            registrar.adaptation(SKILL, perk.id, () -> new ApotheologyPerk(perk));
        }
        registrar.messages(messages.build());
        registrar.listener(new Unlocks());
    }

    private static int benefit(Player user, Perk perk) {
        if (!(user instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)
                || !ApotheologyProgress.has(player, perk.proof)) return 0;
        var profile = AuramAdapt.profile(player);
        if (profile == null || !AuramSkills.permits(profile, SKILL)) return 0;
        return AdaptApi.content().adaptation(perk.id)
                .map(adaptation -> Math.min(3, adaptation.getActiveLevel(profile.player())) * perk.amount).orElse(0);
    }

    public static int enchantCost(Player user, int originalCost) {
        if (originalCost <= 1) return originalCost;
        int savedPercent = benefit(user, Perk.INSCRIPTION);
        return Math.max(1, originalCost - (int) ((long) originalCost * savedPercent / 100));
    }

    public static void salvage(Player user, Level level, ItemStack input, List<ItemStack> output) {
        var rarity = AffixHelper.getRarity(input);
        var material = AffixHelper.hasAffixes(input) && rarity.isBound() ? rarity.get().getMaterial() : Items.AIR;
        var recovered = output.stream().filter(stack -> !stack.isEmpty() && stack.is(material)).findFirst().orElse(ItemStack.EMPTY);
        int chance = benefit(user, Perk.SALVAGE);
        if (chance > 0 && !recovered.isEmpty() && user.getRandom().nextInt(100) < chance) {
            ItemStack intact = input.copy();
            if (intact.isDamageableItem()) intact.setDamageValue(0);
            int cap = SalvagingMenu.getBestPossibleSalvageResults(level, intact).stream()
                    .filter(stack -> stack.is(material)).mapToInt(ItemStack::getCount).max().orElse(0);
            if (recovered.getCount() < Math.min(cap, recovered.getMaxStackSize())) recovered.grow(1);
        }
        ApotheologyProgress.reclaimed(user, !recovered.isEmpty());
    }

    public static int dustRebate(Player user, int paid) {
        return Math.min(Math.max(0, paid - 1), benefit(user, Perk.CUT));
    }

    public static int spawnerWear(Player user, int damage) {
        return damage - (int) ((long) damage * benefit(user, Perk.SPAWNER) / 100);
    }

    public static int charmWear(ServerPlayer user, int damage) {
        int chance = benefit(user, Perk.CHARM);
        return chance > 0 && user.getRandom().nextInt(100) < chance ? 0 : damage;
    }

    public static void extraArrows(Player user, ItemStack result) {
        if (!(user instanceof ServerPlayer player) || result.isEmpty()) return;
        var id = BuiltInRegistries.ITEM.getKey(result.getItem());
        if (!result.is(Items.ARROW) && !("apotheosis".equals(id.getNamespace()) && FLETCHED.contains(id.getPath()))) return;
        int amount = benefit(player, Perk.ARROWS);
        if (amount > 0) player.getInventory().placeItemBackInInventory(result.copyWithCount(amount));
    }

    public static final class Unlocks {
        @Handle
        public void beforeLearn(AdaptationLearnEvent event) {
            if (!SKILL.equals(event.skill()) || event.forced() || !(event.player() instanceof ModPlayerRef reference)) return;
            for (Perk perk : Perk.values()) {
                if (perk.id.equals(event.adaptation()) && !ApotheologyProgress.has(reference.handle(), perk.proof)) {
                    event.setCancelled(true);
                    reference.handle().displayClientMessage(Component.literal(perk.description), true);
                    return;
                }
            }
        }
    }

    private static final class ApotheologyPerk extends SimpleAdaptation<RankedConfig> {
        private final Perk perk;

        private ApotheologyPerk(Perk perk) {
            super(perk.id);
            this.perk = perk;
            registerConfiguration(RankedConfig.class);
            setIcon(Icon.item(perk.icon).sprite(Id.of("auram", "gui/adaptation/" + perk.id.path())));
        }

        @Override
        public void addStats(int level, StatLines lines) {
            int rank = Math.max(1, Math.min(level, 3));
            lines.addLore(perk.rankText.formatted(rank * perk.amount));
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
