package art.arcane.auram;

import art.arcane.auram.client.launch.LaunchProgress;
import art.arcane.auram.command.IncendiumTypeHint;
import art.arcane.auram.join.RockLootFingerprint;
import art.arcane.auram.util.CachedRecipe;
import art.arcane.auram.util.LootHelper;
import art.arcane.auram.util.RecipeCache;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.Map;

@Mod.EventBusSubscriber(modid = Auram.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class Server {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation LOGICRAFT_GUIDE = ResourceLocation.tryParse("ggunz:recipe/recipe");

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && player.server.getFunctions().get(LOGICRAFT_GUIDE).isPresent()) {
            // Skip the automatic tick grant. The recipe advancement uses the
            // same function directly and still gives the guide when crafted.
            player.addTag("recipeggiven");
        }
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        refreshRecipeCache(event.getServer(), "server start");
        if (event.getServer().isDedicatedServer()) LaunchProgress.finish();
    }

    @SubscribeEvent
    public static void onTagsUpdated(TagsUpdatedEvent event) {
        IncendiumTypeHint.tagsUpdated();
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) {
            MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
            if (server != null) {
                refreshRecipeCache(server, "tag reload");
            }
        }
    }

    private static void refreshRecipeCache(MinecraftServer server, String phase) {
        long start = System.nanoTime();
        String fingerprint = RockLootFingerprint.capture(server);
        long fingerprintMs = (System.nanoTime() - start) / 1_000_000;
        if (RecipeCache.matches(fingerprint)) {
            LOGGER.info("Reused {} Auram rock recipes at {} in {} ms",
                    RecipeCache.RECIPE_MAP.size(), phase, (System.nanoTime() - start) / 1_000_000);
            reportMissingVirtualRecipes();
            return;
        }
        ServerLevel level = server.overworld();
        Map<ResourceLocation, CachedRecipe> newMappings = new HashMap<>();

        Auram.BYPASS_ROCK_GENERATION = true;
        
        try {
            Auram.ROCK_ITEM_TO_ORE_BLOCK.forEach((rockItem, oreBlock) -> {
                ItemStack drop = LootHelper.getMaxedFakeDrop(oreBlock, level);

                if (!drop.isEmpty()) {
                    ResourceLocation rockId = ForgeRegistries.ITEMS.getKey(rockItem);
                    ResourceLocation dropId = ForgeRegistries.ITEMS.getKey(drop.getItem());

                    if (rockId != null && dropId != null && !rockId.equals(dropId)) {
                        newMappings.put(rockId, new CachedRecipe(dropId.toString(), drop.getCount()));
                    }
                }
            });
        } finally {
            Auram.BYPASS_ROCK_GENERATION = false;
        }

        RecipeCache.save(newMappings, fingerprint);
        RecipeCache.RECIPE_MAP.clear();
        newMappings.forEach((k, v) -> RecipeCache.RECIPE_MAP.put(k.toString(), v));

        LOGGER.info("Calculated {} Auram rock recipes at {} in {} ms ({} ms fingerprint, {} virtual recipes)",
                newMappings.size(), phase, (System.nanoTime() - start) / 1_000_000, fingerprintMs, Data.VIRTUAL_FILE_COUNT);
        reportMissingVirtualRecipes();
    }

    private static void reportMissingVirtualRecipes() {
        if (!RecipeCache.RECIPE_MAP.isEmpty() && Data.VIRTUAL_FILE_COUNT == 0) {
            System.out.println("Auram: First run detected. Please run /reload or Restart to activate recipes.");
        }
    }
}
