package art.arcane.auram.compat.butchery;

import art.arcane.auram.compat.adapt.GameplaySkillXp;
import net.mcreator.butchery.world.inventory.MeatgrinderguiMenu;
import net.mcreator.butchery.world.inventory.PestleandmotarguiMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

import java.util.UUID;

public final class ButcherWorkshop {
    private static final String BASIN_RANK = "auram.butcher.basin_rank";
    private static final String SPIT_BATCH = "auram.butcher.spit_batch";
    private static final String SPIT_RANK = "auram.butcher.spit_rank";
    private static final String GRINDER_OPERATOR = "auram.butcher.grinder_operator";
    private static final TagKey<Item> CLEAVER = ItemTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("forge", "cleaver"));
    private static final TagKey<Item> KNIFE = ItemTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("forge", "skinning_knife"));

    private ButcherWorkshop() {}

    public static String blockPath(BlockState state) {
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id.getNamespace().equals("butchery") ? id.getPath() : "";
    }

    public static int stage(BlockState state) {
        return state.getBlock().getStateDefinition().getProperty("blockstate") instanceof IntegerProperty property
                ? state.getValue(property) : -1;
    }

    public static int fluid(LevelAccessor world, BlockPos pos) {
        var tile = world.getBlockEntity(pos);
        if (tile == null) return 0;
        return tile.getCapability(ForgeCapabilities.FLUID_HANDLER).map(handler ->
                handler.getTanks() == 0 ? 0 : handler.getFluidInTank(0).getAmount()).orElse(0);
    }

    public static int count(LevelAccessor world, BlockPos pos, int slot) {
        var tile = world.getBlockEntity(pos);
        if (tile == null) return 0;
        return tile.getCapability(ForgeCapabilities.ITEM_HANDLER).map(handler ->
                slot >= handler.getSlots() ? 0 : handler.getStackInSlot(slot).getCount()).orElse(0);
    }

    public static void filledBasin(ServerPlayer player, ServerLevel world, BlockPos pos) {
        var tile = world.getBlockEntity(pos);
        if (tile == null) return;
        tile.getPersistentData().putInt(BASIN_RANK, ButcherAdaptations.benefit(player, ButcherAdaptations.Perk.BASIN));
        tile.setChanged();
        ButcherProgress.work(player, "basin/filled", 9, 0, 0);
    }

    public static int basinDelay(ServerLevel world, BlockPos pos, int delay) {
        var tile = world.getBlockEntity(pos);
        if (tile == null) return delay;
        return (int) ButcherAdaptations.reduced(delay, Math.min(25, tile.getPersistentData().getInt(BASIN_RANK)));
    }

    public static void loadedSpit(ServerLevel world, BlockPos pos, ServerPlayer player) {
        var tile = world.getBlockEntity(pos);
        if (tile == null) return;
        tile.getPersistentData().putUUID(SPIT_BATCH, UUID.randomUUID());
        tile.getPersistentData().putInt(SPIT_RANK, ButcherAdaptations.benefit(player, ButcherAdaptations.Perk.HEAT));
        tile.setChanged();
    }

    public static int cookedWindow(LevelAccessor world, BlockPos pos, int delay) {
        var tile = world.getBlockEntity(pos);
        if (tile == null) return delay;
        int bonus = Math.max(0, Math.min(45, tile.getPersistentData().getInt(SPIT_RANK)));
        return delay + delay * bonus / 100;
    }

    public static Runnable burnCurrentRoast(LevelAccessor world, BlockPos pos, Runnable callback) {
        var tile = world.getBlockEntity(pos);
        if (tile == null || !tile.getPersistentData().hasUUID(SPIT_BATCH)) return callback;
        UUID batch = tile.getPersistentData().getUUID(SPIT_BATCH);
        return () -> {
            var current = world.getBlockEntity(pos);
            if (current == null) return;
            var data = current.getPersistentData();
            if (data.hasUUID(SPIT_BATCH) && data.getUUID(SPIT_BATCH).equals(batch)) callback.run();
        };
    }

    public static void processed(ServerPlayer player, BlockState before, BlockState after, BlockState belowBefore,
                                 BlockState belowAfter, ItemStack tool, int beforeFluid, int afterFluid, boolean startedBleeding) {
        String block = blockPath(before);
        String item = ButcherProgress.itemPath(tool);
        if (block.isEmpty() || before == after && belowBefore == belowAfter && beforeFluid == afterFluid && !startedBleeding) return;
        if ("hook".equals(block) && carcass(blockPath(belowAfter)) && belowBefore != belowAfter) {
            ButcherProgress.work(player, "work/hang", 13, 2, 30);
        } else if (startedBleeding) {
            ButcherProgress.work(player, "work/drain", 15, 2, 48);
        } else if (carcass(block) && (tool.is(CLEAVER) || item.endsWith("_cleaver"))) {
            ButcherProgress.work(player, block.contains("drained") || block.contains("cut") ? "work/cut" : "work/drain",
                    15, 2, 48);
        } else if (carcass(block) && (tool.is(KNIFE) || item.endsWith("_skinning_knife"))) {
            ButcherProgress.work(player, "work/skin", 14, 2, 32);
        } else if (carcass(block) && item.endsWith("_hammer")) {
            ButcherProgress.work(player, "work/shell", 15, 2, 24);
        } else if ("blood_grate".equals(block) && beforeFluid > afterFluid) {
            ButcherProgress.work(player, "grate/draw", 14, 2, 32);
        }
    }

    public static boolean bleeding(LevelAccessor level, BlockPos pos) {
        var tile = level.getBlockEntity(pos);
        return tile != null && tile.getPersistentData().getBoolean("isBleeding");
    }

    public static boolean carcass(String path) {
        return path.contains("carcass") || path.contains("corpse");
    }

    public static int[] outputSlots(AbstractContainerMenu menu) {
        if (menu instanceof MeatgrinderguiMenu) return new int[]{3, 5};
        if (menu instanceof PestleandmotarguiMenu) return new int[]{1};
        return null;
    }

    public static void productTaken(ServerPlayer player, AbstractContainerMenu menu, ItemStack result) {
        if (menu instanceof MeatgrinderguiMenu grinder) {
            ButcherProgress.work(player, "grinder/output", 15, 3, 70);
            String key = ButcherProgress.itemPath(result);
            if (!key.isEmpty()) ButcherProgress.work(player, "grinder/" + key, 7, 0, 0);
            registerGrinder(grinder, player);
        } else if (menu instanceof PestleandmotarguiMenu) {
            ButcherProgress.work(player, "mortar/output", 14, 2, 45);
        }
    }

    public static void registerGrinder(MeatgrinderguiMenu grinder, ServerPlayer player) {
        if (!GameplaySkillXp.eligible(player) || !grinder.stillValid(player)) return;
        var tile = grinder.world.getBlockEntity(new BlockPos(grinder.x, grinder.y, grinder.z));
        if (tile != null) tile.getPersistentData().putUUID(GRINDER_OPERATOR, player.getUUID());
    }

    public static double grinderProgress(LevelAccessor world, BlockPos pos, double amount) {
        if (!(world instanceof ServerLevel level)) return amount;
        var tile = level.getBlockEntity(pos);
        if (tile == null || !tile.getPersistentData().hasUUID(GRINDER_OPERATOR)) return amount;
        var player = level.getServer().getPlayerList().getPlayer(tile.getPersistentData().getUUID(GRINDER_OPERATOR));
        if (player == null || !(player.containerMenu instanceof MeatgrinderguiMenu grinder)
                || grinder.x != pos.getX() || grinder.y != pos.getY() || grinder.z != pos.getZ()
                || grinder.world != level || !grinder.stillValid(player)) return amount;
        int bonus = ButcherAdaptations.benefit(player, ButcherAdaptations.Perk.GRINDER);
        return amount + bonus / (100d - bonus);
    }
}
