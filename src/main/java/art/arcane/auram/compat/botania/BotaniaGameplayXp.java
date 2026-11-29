package art.arcane.auram.compat.botania;

import art.arcane.auram.compat.adapt.GameplaySkillXp;
import art.arcane.auram.mixin.botania.GaiaParticipantsXpMixin;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import vazkii.botania.api.recipe.ManaInfusionRecipe;
import vazkii.botania.api.recipe.RunicAltarRecipe;
import vazkii.botania.common.crafting.BotaniaRecipeTypes;
import vazkii.botania.common.entity.GaiaGuardianEntity;

import java.util.List;

public final class BotaniaGameplayXp {
    private BotaniaGameplayXp() {}

    static void install() {
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(BotaniaGameplayXp::onTableCraft);
        bus.addListener(EventPriority.LOWEST, BotaniaGameplayXp::onGaiaDefeated);
    }

    private static void onTableCraft(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getCrafting().isEmpty()
                || !"botania".equals(BuiltInRegistries.ITEM.getKey(event.getCrafting().getItem()).getNamespace())) return;

        // Ignore one-ingredient storage, decoration and material unpacking recipes.
        var grid = event.getInventory();
        int ingredientSlots = 0;
        for (int i = 0; i < grid.getContainerSize(); i++) {
            if (!grid.getItem(i).isEmpty()) ingredientSlots++;
        }
        if (ingredientSlots > 1) repeat(player, "workbench", 4 + ingredientSlots, 120);
    }

    public static void nativeRecipe(ServerPlayer player, Recipe<?> recipe, List<ItemStack> outputs) {
        var type = recipe.getType();
        if (type == BotaniaRecipeTypes.PETAL_TYPE) {
            if (produced(outputs)) repeat(player, "apothecary", 12, 240);
        } else if (recipe instanceof RunicAltarRecipe rune) {
            if (produced(outputs)) repeat(player, "runic_altar", 16 + Math.min(20, rune.getManaUsage() / 1_000), 240);
        } else if (recipe instanceof ManaInfusionRecipe infusion) {
            if (produced(outputs)) repeat(player, "mana_infusion", 6 + Math.min(18, infusion.getManaToConsume() / 2_000), 240);
        } else if (type == BotaniaRecipeTypes.TERRA_PLATE_TYPE && produced(outputs)) {
            repeat(player, "terrasteel", 45, 240);
        }
    }

    private static boolean produced(List<ItemStack> outputs) {
        return outputs.stream().anyMatch(stack -> !stack.isEmpty());
    }

    static void openedAlfheim(ServerPlayer player) {
        GameplaySkillXp.first(player, BotaniaProgress.SKILL, "alfheim", "funded_portal", 45);
    }

    public static void corporea(ServerPlayer player, int extracted) {
        if (extracted > 0) repeat(player, "corporea", Math.min(12, 2 + (31 - Integer.numberOfLeadingZeros(extracted))), 36);
    }

    private static void onGaiaDefeated(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof GaiaGuardianEntity guardian)
                || !(guardian.level() instanceof ServerLevel level)) return;
        int xp = guardian.isHardMode() ? 120 : 75;
        for (var uuid : ((GaiaParticipantsXpMixin) guardian).auram$participants()) {
            if (level.getPlayerByUUID(uuid) instanceof ServerPlayer player) repeat(player, "gaia", xp, 360);
        }
    }

    private static void repeat(ServerPlayer player, String activity, int amount, int limit) {
        GameplaySkillXp.repeated(player, BotaniaProgress.SKILL, activity, amount, limit);
    }
}
