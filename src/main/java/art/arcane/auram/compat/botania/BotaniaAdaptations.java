package art.arcane.auram.compat.botania;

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
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import vazkii.botania.common.block.BotaniaBlocks;
import vazkii.botania.common.block.block_entity.mana.ManaPoolBlockEntity;
import vazkii.botania.common.entity.GaiaGuardianEntity;
import vazkii.botania.common.handler.EquipmentHandler;
import vazkii.botania.common.item.BotaniaItems;
import vazkii.botania.common.item.equipment.bauble.SojournersSashItem;

public final class BotaniaAdaptations {
    private static final Id SKILL = Id.parse(BotaniaProgress.SKILL.toString());

    private BotaniaAdaptations() {}

    enum Ability {
        PETAL("petal_keeper", "Petal Keeper", "white_petal",
                "Finish a Petal Apothecary recipe yourself. Your own wheat-seed finishes occasionally return one seed.",
                "Return a seed every 4 crafts", "Return a seed every 3 crafts", "Return a seed every 2 crafts"),
        STEWARD("mana_steward", "Mana Steward", "twig_wand",
                "Obtain a Runic Altar. Sneak with a Wand of the Forest and aim at a Mana Pool to inspect it.",
                "Mana fill from 6 blocks", "Adds transfer mode from 9 blocks", "Adds exact mana and capacity from 12 blocks"),
        RUNES("runescribe", "Runescribe", "rune_mana",
                "Finish a Runic Altar recipe yourself. Your own wand finishes occasionally return one Livingrock.",
                "Return Livingrock every 5 crafts", "Return two Livingrock per 7 crafts", "Return two Livingrock per 5 crafts"),
        ARMOR("living_armorer", "Living Armorer", "manasteel_chestplate",
                "Obtain Terrasteel. Manasteel, Elementium and Terrasteel armor take less wear before mana repair.",
                "16% less incoming wear", "32% less incoming wear", "48% less incoming wear"),
        STEP("canopy_step", "Canopy Step", "travel_belt",
                "Successfully open the Alfheim portal. Fall damage is reduced further while wearing a Botania travel sash.",
                "20% less fall damage", "40% less fall damage", "60% less fall damage"),
        GAIA("gaia_resolve", "Gaia Resolve", "life_essence",
                "Defeat a Guardian of Gaia. Take less damage from the Guardian’s own attacks in later rituals.",
                "10% less Guardian damage", "20% less Guardian damage", "30% less Guardian damage");

        final Id id;
        final String name;
        final Id icon;
        final String description;
        final String[] ranks;

        Ability(String path, String name, String icon, String description, String... ranks) {
            id = Id.of("auram", "elven/" + path);
            this.name = name;
            this.icon = Id.of("botania", icon);
            this.description = description;
            this.ranks = ranks;
        }
    }

    static void register(ContentRegistrar registrar) {
        var messages = MessageBundle.builder();
        for (Ability ability : Ability.values()) {
            String prefix = "adaptation." + ability.id.path().replace('/', '.');
            messages.message(prefix + ".name", ability.name);
            messages.message(prefix + ".description", ability.description);
            registrar.adaptation(SKILL, ability.id, () -> new ElvenPerk(ability));
        }
        registrar.messages(messages.build());
        registrar.listener(new Unlocks());
    }

    private static boolean qualifies(ServerPlayer player, Ability ability) {
        if (!BotaniaProgress.discovered(player)) return false;
        return switch (ability) {
            case PETAL -> BotaniaProgress.flag(player, "apothecary_craft");
            case STEWARD -> BotaniaProgress.advancement(player, "main/runic_altar_pickup");
            case RUNES -> BotaniaProgress.flag(player, "rune_craft");
            case ARMOR -> BotaniaProgress.advancement(player, "main/terrasteel_pickup");
            case STEP -> BotaniaProgress.hasOpenedAlfheim(player);
            case GAIA -> BotaniaProgress.advancement(player, "main/gaia_guardian_kill");
        };
    }

    private static int rank(ServerPlayer player, Ability ability) {
        if (!BotaniaProgress.eligible(player)) return 0;
        var profile = AuramAdapt.profile(player);
        if (profile == null || !AuramSkills.permits(profile, SKILL)) return 0;
        var perk = AdaptApi.content().adaptation(ability.id).orElse(null);
        if (perk == null) return 0;
        int level = perk.getActiveLevel(profile.player());
        return level > 0 && qualifies(player, ability) ? Math.min(level, ability.ranks.length) : 0;
    }

    public static void apothecaryCraft(Entity owner, ItemStack reagent) {
        if (!(owner instanceof ServerPlayer player) || !BotaniaProgress.eligible(player)) return;
        BotaniaProgress.mark(player, "apothecary_craft");
        if (!reagent.is(Items.WHEAT_SEEDS) || player.getAbilities().instabuild) return;
        int rank = rank(player, Ability.PETAL);
        if (rank > 0 && BotaniaProgress.countCraft(player, "petal_refund", 10 - 2 * rank)) {
            player.getInventory().placeItemBackInInventory(new ItemStack(Items.WHEAT_SEEDS));
        }
    }

    public static void runeCraft(ServerPlayer player) {
        if (!BotaniaProgress.eligible(player)) return;
        BotaniaProgress.mark(player, "rune_craft");
        if (player.getAbilities().instabuild) return;
        int rank = rank(player, Ability.RUNES);
        int interval = rank == 1 ? 10 : 11 - 2 * rank;
        if (rank > 0 && BotaniaProgress.countCraft(player, "rune_refund", interval)) {
            player.getInventory().placeItemBackInInventory(new ItemStack(BotaniaBlocks.livingrock));
        }
    }

    public static int armorWear(ServerPlayer player, int amount) {
        if (amount <= 0) return amount;
        int rank = rank(player, Ability.ARMOR);
        if (rank == 0) return amount;
        long savings = (long) amount * rank * 16;
        int saved = (int) (savings / 100);
        if (player.getRandom().nextInt(100) < savings % 100) saved++;
        return amount - saved;
    }

    static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        int rank = rank(player, Ability.STEP);
        if (rank > 0 && !EquipmentHandler.findOrEmpty(
                stack -> stack.getItem() instanceof SojournersSashItem, player).isEmpty()) {
            event.setDamageMultiplier(event.getDamageMultiplier() * (1.0F - rank * 0.20F));
        }
    }

    static void onHurt(LivingHurtEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSource().getEntity() instanceof GaiaGuardianEntity) {
            int rank = rank(player, Ability.GAIA);
            if (rank > 0) event.setAmount(event.getAmount() * (1.0F - rank * 0.10F));
        }
    }

    static void inspectPool(ServerPlayer player) {
        if (!player.getMainHandItem().is(BotaniaItems.twigWand) && !player.getOffhandItem().is(BotaniaItems.twigWand)) return;
        int rank = rank(player, Ability.STEWARD);
        if (rank == 0 || !(player.pick(3 + 3 * rank, 1.0F, false) instanceof BlockHitResult hit)
                || hit.getType() == HitResult.Type.MISS || !player.serverLevel().hasChunkAt(hit.getBlockPos())
                || !(player.serverLevel().getBlockEntity(hit.getBlockPos()) instanceof ManaPoolBlockEntity pool)) return;
        int capacity = pool.getMaxMana();
        if (capacity <= 0) return;
        int mana = pool.getCurrentMana();
        var message = Component.translatable("auram.botania.pool.fill", (int) (100L * mana / capacity));
        if (rank >= 2) message.append(" · ").append(Component.translatable(pool.isOutputtingPower()
                ? "auram.botania.pool.output" : "auram.botania.pool.input"));
        if (rank >= 3) message.append(" · ").append(Component.translatable("auram.botania.pool.exact", mana, capacity));
        player.displayClientMessage(message, true);
    }

    public static final class Unlocks {
        @Handle
        public void beforeLearn(AdaptationLearnEvent event) {
            if (!SKILL.equals(event.skill()) || event.forced() || !(event.player() instanceof ModPlayerRef reference)) return;
            for (Ability ability : Ability.values()) {
                if (ability.id.equals(event.adaptation()) && !qualifies(reference.handle(), ability)) {
                    event.setCancelled(true);
                    reference.handle().displayClientMessage(Component.literal(ability.description), true);
                    return;
                }
            }
        }
    }

    private static final class ElvenPerk extends SimpleAdaptation<RankedConfig> {
        private final Ability ability;

        private ElvenPerk(Ability ability) {
            super(ability.id);
            this.ability = ability;
            registerConfiguration(RankedConfig.class);
            setIcon(ability.icon);
        }

        @Override
        public void addStats(int level, StatLines lines) {
            lines.addLore(ability.ranks[Math.max(0, Math.min(level - 1, ability.ranks.length - 1))]);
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
