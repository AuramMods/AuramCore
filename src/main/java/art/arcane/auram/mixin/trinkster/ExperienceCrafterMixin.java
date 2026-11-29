package art.arcane.auram.mixin.trinkster;

import art.arcane.auram.compat.adapt.GameplaySkillXp;
import art.arcane.auram.compat.trinkster.TrinksterAdaptations;
import art.arcane.auram.compat.trinkster.TrinksterProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mcjty.fancytrinkets.modules.xpcrafter.blocks.ExperienceCrafterBE;
import mcjty.lib.typed.TypedMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = ExperienceCrafterBE.class, remap = false)
abstract class ExperienceCrafterMixin {
    @WrapMethod(method = "lambda$static$4")
    private static void auram$craft(ExperienceCrafterBE machine, Player requester, TypedMap arguments, Operation<Void> original) {
        var access = (ExperienceCrafterAccess) machine;
        if (!(requester instanceof ServerPlayer player) || !canRecord(machine, player)
                || !access.auram$items().getStackInSlot(ExperienceCrafterBE.SLOT_OUTPUT).isEmpty()) {
            original.call(machine, requester, arguments);
            return;
        }
        var recipe = access.auram$recipe().orElse(null);
        int stored = machine.getExperience();
        original.call(machine, requester, arguments);
        var result = access.auram$items().getStackInSlot(ExperienceCrafterBE.SLOT_OUTPUT);
        var variant = TrinksterProgress.variant(player.level(), result);
        if (recipe == null || variant == null) return;
        var recipeId = recipe.getId();
        if (!TrinksterProgress.MOD.equals(recipeId.getNamespace())) return;
        TrinksterProgress.work(player, "craft/" + variant.getPath(), 12, "equipment_craft", 1, 18);
        TrinksterProgress.work(player, "bench/craft", 9, "equipment_craft", 0, 0);
        if (!recipeId.getPath().endsWith("_reforge")) return;
        TrinksterProgress.work(player, "bench/reforge", 14, "reforge", 1, 18);
        int spent = stored - machine.getExperience();
        if (spent <= 0) return;
        int percent = TrinksterAdaptations.benefit(player, TrinksterAdaptations.Perk.REFORGE);
        TrinksterProgress.work(player, "bench/reforge_paid", 16, "reforge", 0, 0);
        int retained = (int) (spent * (long) percent / 100);
        if (retained > 0) {
            access.auram$experience(machine.getExperience() + retained);
            machine.setChanged();
        }
    }

    @WrapMethod(method = "fillExperience")
    private void auram$fill(ServerPlayer player, Operation<Void> original) {
        var machine = (ExperienceCrafterBE) (Object) this;
        boolean local = canRecord(machine, player);
        int stored = machine.getExperience();
        int playerXp = local ? totalExperience(player) : 0;
        original.call(player);
        if (local && machine.getExperience() > stored && totalExperience(player) < playerXp) {
            TrinksterProgress.work(player, "bench/deposit", 8, "vanilla_experience", 1, 12);
        }
    }

    private static int totalExperience(ServerPlayer player) {
        return ExperienceCrafterBE.getTotalXpForLevel(player.experienceLevel)
                + (int) (player.experienceProgress * player.getXpNeededForNextLevel());
    }

    private static boolean canRecord(ExperienceCrafterBE machine, ServerPlayer player) {
        return GameplaySkillXp.eligible(player) && machine.getLevel() == player.level() && !machine.isRemoved()
                && player.distanceToSqr(machine.getBlockPos().getCenter()) <= 64;
    }
}
