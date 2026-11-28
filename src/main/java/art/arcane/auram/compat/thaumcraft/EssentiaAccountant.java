package art.arcane.auram.compat.thaumcraft;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.recipe.ResearchGate;
import com.leclowndu93150.thaumaturge.content.essentia.jar.AbstractBlockEntityJar;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityInfusionMatrix;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionRecipe;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

final class EssentiaAccountant {
    private static final String RECIPE = "essentia_pin_recipe";
    private static final String ASPECT = "essentia_pin_aspect";

    private EssentiaAccountant() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("auram").then(Commands.literal("essentia")
                .then(Commands.literal("pin")
                        .then(Commands.argument("recipe", ResourceLocationArgument.id())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(
                                        context.getSource().getLevel().getRecipeManager().getRecipes().stream()
                                                .filter(InfusionRecipe.class::isInstance).map(InfusionRecipe.class::cast)
                                                .filter(recipe -> known(context.getSource().getPlayer(), recipe))
                                                .map(InfusionRecipe::getId), builder))
                                .then(Commands.argument("aspect", ResourceLocationArgument.id())
                                        .suggests((context, builder) -> {
                                            ServerPlayer player = context.getSource().getPlayer();
                                            var recipe = recipe(player, ResourceLocationArgument.getId(context, "recipe"));
                                            if (recipe == null) return builder.buildFuture();
                                            return SharedSuggestionProvider.suggestResource(
                                                    recipe.aspectRequirements().resolve(player.level().registryAccess())
                                                            .choices().stream().flatMap(holder -> holder.unwrapKey().stream())
                                                            .map(ResourceKey::location), builder);
                                        })
                                        .executes(context -> pin(context.getSource(),
                                                ResourceLocationArgument.getId(context, "recipe"),
                                                ResourceLocationArgument.getId(context, "aspect"))))))
                .then(Commands.literal("clear").executes(context -> clear(context.getSource())))));
    }

    private static boolean known(ServerPlayer player, InfusionRecipe recipe) {
        return player != null && ResearchGate.passes(player, recipe.researchGate().orElse(null));
    }

    private static InfusionRecipe recipe(ServerPlayer player, ResourceLocation id) {
        if (player == null || id == null) return null;
        var recipe = player.level().getRecipeManager().byKey(id).orElse(null);
        return recipe instanceof InfusionRecipe infusion && known(player, infusion) ? infusion : null;
    }

    private static int demand(ServerPlayer player, ResourceLocation recipeId, ResourceKey<IAspect> aspect) {
        var recipe = recipe(player, recipeId);
        if (recipe == null) return 0;
        return recipe.aspectRequirements().resolve(player.level().registryAccess()).demands().stream()
                .filter(demand -> demand.choices().stream().anyMatch(choice -> choice.is(aspect)))
                .mapToInt(demand -> demand.amount()).findFirst().orElse(0);
    }

    private static int pin(CommandSourceStack source, ResourceLocation recipe, ResourceLocation aspect) {
        ServerPlayer player = source.getPlayer();
        if (player == null || ThaumcraftAdaptations.rank(player, ThaumcraftAdaptations.Ability.ACCOUNTANT) == 0) {
            source.sendFailure(Component.translatable("auram.thaumcraft.essentia.inactive"));
            return 0;
        }
        if (demand(player, recipe, ResourceKey.create(IAspect.REGISTRY_KEY, aspect)) == 0) {
            source.sendFailure(Component.translatable("auram.thaumcraft.essentia.unknown"));
            return 0;
        }
        var state = ThaumcraftAdaptations.playerData(player);
        state.putString(RECIPE, recipe.toString());
        state.putString(ASPECT, aspect.toString());
        ThaumcraftAdaptations.save(player, state);
        source.sendSuccess(() -> Component.translatable("auram.thaumcraft.essentia.pinned", aspect.getPath()), false);
        return 1;
    }

    private static int clear(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) return 0;
        var state = ThaumcraftAdaptations.playerData(player);
        state.remove(RECIPE);
        state.remove(ASPECT);
        ThaumcraftAdaptations.save(player, state);
        source.sendSuccess(() -> Component.translatable("auram.thaumcraft.essentia.cleared"), false);
        return 1;
    }

    static Component inspect(ServerPlayer player, int rank) {
        var aim = player.pick(5.0, 1.0F, false);
        if (!(aim instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        var level = player.serverLevel();
        var center = hit.getBlockPos();
        if (!level.hasChunkAt(center)) return null;
        var lookedAt = level.getBlockEntity(center);
        if (!(lookedAt instanceof AbstractBlockEntityJar) && !(lookedAt instanceof BlockEntityInfusionMatrix)) return null;
        var state = ThaumcraftAdaptations.playerData(player);
        if (!state.contains(ASPECT)) return Component.translatable("auram.thaumcraft.essentia.hint");
        ResourceLocation id = ResourceLocation.tryParse(state.getString(ASPECT));
        if (id == null) return Component.translatable("auram.thaumcraft.essentia.hint");
        var aspect = ResourceKey.create(IAspect.REGISTRY_KEY, id);
        int required = demand(player, ResourceLocation.tryParse(state.getString(RECIPE)), aspect);
        if (required == 0) return Component.translatable("auram.thaumcraft.essentia.unknown");

        int radius = 4 + rank * 4;
        long available = 0;
        for (int x = (center.getX() - radius) >> 4; x <= (center.getX() + radius) >> 4; x++) {
            for (int z = (center.getZ() - radius) >> 4; z <= (center.getZ() + radius) >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var block : chunk.getBlockEntities().values()) {
                    BlockPos pos = block.getBlockPos();
                    if (block instanceof AbstractBlockEntityJar jar && aspect.equals(jar.aspectFilterKey())
                            && aspect.equals(jar.aspectKey()) && center.distSqr(pos) <= radius * radius) {
                        available += jar.amount();
                    }
                }
            }
        }
        return Component.translatable("auram.thaumcraft.essentia.count", id.getPath(), available, required);
    }
}
