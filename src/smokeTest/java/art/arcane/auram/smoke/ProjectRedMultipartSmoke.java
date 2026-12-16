package art.arcane.auram.smoke;

import codechicken.multipart.block.TileMultipart;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/**
 * Places real Project Red wires in one CB Multipart block and breaks them through
 * the server game mode, as a player's break packet would.
 */
public final class ProjectRedMultipartSmoke {
    private static final BlockPos POS = new BlockPos(0, 100, 0);
    // Top surface of the floor wire's center.
    private static final Vec3 FLOOR_WIRE = new Vec3(0.5, 100.06, 0.5);
    private static final Vec3 WALL_WIRE = new Vec3(0.5, 100.5, 0.06);

    public static void run(MinecraftServer server) {
        ServerLevel level = server.overworld();
        FakePlayer player = FakePlayerFactory.getMinecraft(level);
        Item floorItem = item("projectred_transmission:red_alloy_wire");
        Item wallItem = item("projectred_transmission:white_insulated_wire");
        level.getChunk(POS);
        level.setBlockAndUpdate(POS.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(POS.north(), Blocks.STONE.defaultBlockState());
        List<String> failures = new ArrayList<>();

        // Pick block uses the client's target, whatever the server-side player position.
        placeBoth(level, player, floorItem, wallItem);
        player.moveTo(30.5, 100, 30.5, 0, -90);
        ItemStack floorPick = level.getBlockState(POS).getCloneItemStack(
                new BlockHitResult(FLOOR_WIRE, Direction.UP, POS, false), level, POS, player);
        ItemStack wallPick = level.getBlockState(POS).getCloneItemStack(
                new BlockHitResult(WALL_WIRE, Direction.SOUTH, POS, false), level, POS, player);
        check(failures, floorPick.is(floorItem), "Pick block on the floor wire returns red alloy wire, got " + floorPick);
        check(failures, wallPick.is(wallItem), "Pick block on the wall wire returns insulated wire, got " + wallPick);

        // Creative break at 4.8 blocks: within creative reach, beyond CB's 4.5 re-trace.
        placeBoth(level, player, floorItem, wallItem);
        player.setGameMode(GameType.CREATIVE);
        lookFrom(player, FLOOR_WIRE, 4.8);
        player.gameMode.destroyBlock(POS);
        check(failures, onlyPart(level, wallItem), "Creative break at 4.8 blocks removes only the floor wire, parts " + parts(level));
        check(failures, drops(level).isEmpty(), "Creative break at 4.8 blocks drops nothing, got " + describe(drops(level)));

        // Survival break drops the targeted part only.
        placeBoth(level, player, floorItem, wallItem);
        lookFrom(player, FLOOR_WIRE, 3.0);
        player.gameMode.destroyBlock(POS);
        check(failures, onlyPart(level, wallItem), "Survival break removes only the floor wire, parts " + parts(level));
        List<ItemEntity> survivalDrops = drops(level);
        check(failures, survivalDrops.size() == 1 && survivalDrops.get(0).getItem().is(floorItem)
                && survivalDrops.get(0).getItem().getCount() == 1, "Survival break drops one red alloy wire, got " + describe(survivalDrops));

        // A miss on a multi-part block must not destroy every part.
        for (GameType mode : new GameType[]{GameType.CREATIVE, GameType.SURVIVAL}) {
            placeBoth(level, player, floorItem, wallItem);
            player.setGameMode(mode);
            player.moveTo(0.5, 104, 6.5, 0, -90);
            player.gameMode.destroyBlock(POS);
            check(failures, parts(level) == 2, mode + " miss keeps both parts, got " + parts(level));
            check(failures, drops(level).isEmpty(), mode + " miss drops nothing, got " + describe(drops(level)));
        }

        // A lone part has only one possible target.
        for (GameType mode : new GameType[]{GameType.CREATIVE, GameType.SURVIVAL}) {
            reset(level);
            player.setGameMode(GameType.SURVIVAL);
            place(level, player, floorItem, POS.below(), Direction.UP);
            player.setGameMode(mode);
            player.moveTo(0.5, 104, 6.5, 0, -90);
            player.gameMode.destroyBlock(POS);
            check(failures, level.getBlockState(POS).isAir(), mode + " break of a lone part with a missed trace removes the block");
            List<ItemEntity> loneDrops = drops(level);
            boolean expected = mode == GameType.CREATIVE ? loneDrops.isEmpty()
                    : loneDrops.size() == 1 && loneDrops.get(0).getItem().is(floorItem);
            check(failures, expected, mode + " lone-part break drops " + (mode == GameType.CREATIVE ? "nothing" : "the part")
                    + ", got " + describe(loneDrops));
        }
        reset(level);
        if (!failures.isEmpty()) throw new AssertionError(failures.size() + " failed: " + String.join(" | ", failures));
        System.out.println("QA_EVT {\"event\":\"projectred-multipart\",\"status\":\"pass\",\"details\":\"Pick block follows the target; creative 4.8-block break drops nothing; survival drops the part; misses keep shared blocks\"}");
    }

    private static void reset(ServerLevel level) {
        level.setBlockAndUpdate(POS, Blocks.AIR.defaultBlockState());
        clearDrops(level);
    }

    private static void check(List<String> failures, boolean condition, String message) {
        System.out.println("QA_CASE " + (condition ? "PASS " : "FAIL ") + message);
        if (!condition) failures.add(message);
    }

    private static String describe(List<ItemEntity> drops) {
        return drops.stream().map(entity -> entity.getItem().toString()).toList().toString();
    }

    private static void placeBoth(ServerLevel level, FakePlayer player, Item floorItem, Item wallItem) {
        reset(level);
        player.setGameMode(GameType.SURVIVAL);
        place(level, player, floorItem, POS.below(), Direction.UP);
        place(level, player, wallItem, POS.north(), Direction.SOUTH);
        require(parts(level) == 2, "Both wires share the block, got " + parts(level));
    }

    private static void place(ServerLevel level, FakePlayer player, Item item, BlockPos against, Direction face) {
        int before = parts(level);
        player.moveTo(0.5, 100, 3.5, 180, 30);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        Vec3 hit = Vec3.atCenterOf(against).relative(face, 0.5);
        player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, against, false)));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        require(parts(level) == before + 1, "Placed " + item + " against " + face + ", parts " + before + " -> " + parts(level));
    }

    /** Puts the eye due south of and above the target at the given distance, looking at it. */
    private static void lookFrom(FakePlayer player, Vec3 target, double distance) {
        double rise = 1.5;
        double run = Math.sqrt(distance * distance - rise * rise);
        Vec3 eye = target.add(0, rise, run);
        player.moveTo(eye.x, eye.y - player.getEyeHeight(), eye.z, 0, 0);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, target);
        double actual = player.getEyePosition().distanceTo(target);
        require(Math.abs(actual - distance) < 0.01, "Eye distance " + actual + " != " + distance);
    }

    private static int parts(ServerLevel level) {
        return level.getBlockEntity(POS) instanceof TileMultipart tile ? tile.getPartList().size() : 0;
    }

    private static boolean onlyPart(ServerLevel level, Item remaining) {
        return level.getBlockEntity(POS) instanceof TileMultipart tile && tile.getPartList().size() == 1
                && tile.getPartList().get(0).getDrops().iterator().next().is(remaining);
    }

    private static List<ItemEntity> drops(ServerLevel level) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(POS).inflate(8));
    }

    private static void clearDrops(ServerLevel level) {
        drops(level).forEach(entity -> entity.remove(Entity.RemovalReason.DISCARDED));
    }

    private static Item item(String id) {
        Item item = ForgeRegistries.ITEMS.getValue(ResourceLocation.parse(id));
        require(item != null && item != net.minecraft.world.item.Items.AIR, "Missing item " + id);
        return item;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
