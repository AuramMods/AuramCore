package art.arcane.auram.origin;

import art.arcane.auramprogression.api.Families;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.stats.Stats;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.common.util.FakePlayer;

public final class AristocratProgress {
    public static final int POWER_WORK = 1_000;
    public static final int HYBRID_WORK = 8_000;
    public static final int SURVIVAL_WORK = 25_000;
    private static final String LEDGER = "Aristocrat";
    private static final String HYBRID = "Hybrid";
    private static final ResourceLocation PEYOTE = ResourceLocation.fromNamespaceAndPath("psychedelicraft", "peyote");

    private AristocratProgress() {}

    static final String[] REQUIREMENTS = {
            "manor", "ambient", "first_edits", "rf", "garden", "dry", "flight"
    };

    static boolean qualifies(ServerPlayer player, String milestone) {
        return switch (milestone) {
            case "arrive" -> true;
            case "manor" -> has(player, "ManorSupplies");
            case "ambient" -> has(player, "AmbientRoh");
            case "first_edits" -> rohTotal(player) >= POWER_WORK;
            case "rf" -> has(player, "PoweredRoh");
            case "garden" -> has(player, "PeyotePlanted") && has(player, "PeyoteHarvested");
            case "dry" -> ModList.get().isLoaded("psychedelicraft")
                    && crafted(player, "psychedelicraft:drying_table") && crafted(player, "psychedelicraft:peyote_joint")
                    && Families.has("auram:drugs", player, "dry/dried_peyote");
            case "flight" -> has(player, "PeyoteFlight");
            case "hybrid" -> rohTotal(player) >= HYBRID_WORK
                    && java.util.Arrays.stream(REQUIREMENTS).allMatch(proof -> qualifies(player, proof));
            case "release" -> (hybrid(player) || OriginApi.isOriginTravelUnlocked(player))
                    && Math.max(placements(player), removals(player)) >= SURVIVAL_WORK;
            default -> false;
        };
    }

    private static boolean crafted(ServerPlayer player, String itemId) {
        var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(itemId)).orElse(null);
        return item != null && player.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0;
    }

    static void onManorContainer(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !eligible(player) || has(player, "ManorSupplies")) return;
        var level = player.serverLevel();
        if (!(level.getBlockEntity(event.getPos()) instanceof BaseContainerBlockEntity)) return;
        var manor = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(StructureSpawn.MANOR.key);
        if (manor != null && level.structureManager().getStructureWithPieceAt(event.getPos(), manor).isValid()) {
            prove(player, "ManorSupplies");
        }
    }

    public static boolean isAristocrat(Player player) {
        return player != null && OriginApi.currentOrigin(player).filter(OriginApi.ARISTOCRAT::equals).isPresent();
    }

    public static boolean isPeyote(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(PEYOTE);
    }

    public static boolean maturePeyote(BlockState state) {
        return isPeyote(state) && state.getOptionalValue(BlockStateProperties.AGE_3).orElse(0) == 3;
    }

    public static boolean mayHarvestPeyote(Player player, BlockState state) {
        return isAristocrat(player) && maturePeyote(state)
                && player.getMainHandItem().canPerformAction(ToolActions.SHEARS_DIG)
                && (!(player instanceof ServerPlayer server) || adventure(server) && !OriginReset.pending(server));
    }

    public static boolean eligible(ServerPlayer player) {
        return !(player instanceof FakePlayer) && !player.isCreative() && !player.isSpectator()
                && !ZeroDimension.contains(player.level()) && !OriginReset.pending(player) && isAristocrat(player)
                && !OriginApi.isOriginTravelUnlocked(player);
    }

    public static boolean hybrid(ServerPlayer player) {
        return isAristocrat(player) && !ZeroDimension.contains(player.level())
                && !OriginApi.isOriginTravelUnlocked(player) && ledger(player).getBoolean(HYBRID);
    }

    public static boolean adventure(ServerPlayer player) {
        return isAristocrat(player) && !ZeroDimension.contains(player.level())
                && !OriginApi.isOriginTravelUnlocked(player) && !ledger(player).getBoolean(HYBRID);
    }

    public static GameType requiredMode(ServerPlayer player) {
        if (hybrid(player)) return GameType.SURVIVAL;
        return adventure(player) ? GameType.ADVENTURE : null;
    }

    static void grantHybrid(ServerPlayer player) {
        prove(player, HYBRID);
        player.setGameMode(GameType.SURVIVAL);
        OriginNetwork.sync(player);
    }

    public static void rohEdit(ServerPlayer player, boolean placed, boolean removed) {
        if ((!placed && !removed) || !eligible(player)) return;
        var profile = OriginApi.profile(player);
        var work = profile.getCompound(LEDGER);
        increment(work, "RohTotal", 1, HYBRID_WORK);
        if (placed) increment(work, "Placed", 1, SURVIVAL_WORK);
        if (removed) increment(work, "Removed", 1, SURVIVAL_WORK);
        save(player, profile, work);
    }

    public static void manualEdits(ServerPlayer player, int placed, int removed) {
        if ((placed == 0 && removed == 0) || !eligible(player) || !hybrid(player)) return;
        var profile = OriginApi.profile(player);
        var work = profile.getCompound(LEDGER);
        increment(work, "Placed", placed, SURVIVAL_WORK);
        increment(work, "Removed", removed, SURVIVAL_WORK);
        save(player, profile, work);
    }

    private static void increment(CompoundTag work, String key, int amount, int max) {
        if (amount > 0) work.putInt(key, Math.min(max, work.getInt(key) + amount));
    }

    public static int rohTotal(ServerPlayer player) {
        return ledger(player).getInt("RohTotal");
    }

    public static int placements(ServerPlayer player) {
        return ledger(player).getInt("Placed");
    }

    public static int removals(ServerPlayer player) {
        return ledger(player).getInt("Removed");
    }

    public static boolean has(ServerPlayer player, String proof) {
        return ledger(player).getBoolean(proof);
    }

    public static void prove(ServerPlayer player, String proof) {
        if (!eligible(player) || has(player, proof)) return;
        var profile = OriginApi.profile(player);
        var work = profile.getCompound(LEDGER);
        work.putBoolean(proof, true);
        save(player, profile, work);
    }

    private static CompoundTag ledger(ServerPlayer player) {
        return OriginApi.profile(player).getCompound(LEDGER);
    }

    private static void save(ServerPlayer player, CompoundTag profile, CompoundTag work) {
        profile.put(LEDGER, work);
        OriginApi.save(player, profile);
    }
}
