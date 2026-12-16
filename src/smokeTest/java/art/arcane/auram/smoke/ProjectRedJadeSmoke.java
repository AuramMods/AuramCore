package art.arcane.auram.smoke;

import codechicken.multipart.api.part.MultiPart;
import codechicken.multipart.block.TileMultipart;
import io.netty.buffer.Unpooled;
import mrtjp.projectred.transmission.part.IBundledCablePart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.registries.ForgeRegistries;
import snownee.jade.impl.BlockAccessorImpl;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Sends Jade's real block data request for Project Red wires and checks what the server returns.
 */
public final class ProjectRedJadeSmoke {
    private static final String PART = "auram:pr_part";
    private static final String SIGNAL = "auram:pr_wire_signal";
    private static final String BUNDLED = "auram:pr_bundled_signal";

    public static void run(MinecraftServer server) throws Exception {
        ServerLevel level = server.overworld();
        FakePlayer player = FakePlayerFactory.getMinecraft(level);
        player.setGameMode(GameType.SURVIVAL);
        List<String> failures = new ArrayList<>();
        StringBuilder nbt = new StringBuilder();

        // A powered red alloy wire and a bundled cable in one block; they never connect.
        BlockPos shared = new BlockPos(0, 100, 0);
        level.setBlockAndUpdate(shared.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(shared.north(), Blocks.STONE.defaultBlockState());
        place(level, player, "projectred_transmission:red_alloy_wire", shared.below(), Direction.UP);
        place(level, player, "projectred_transmission:neutral_bundled_wire", shared.north(), Direction.SOUTH);
        TileMultipart sharedTile = tile(level, shared);
        MultiPart floorWire = sharedTile.getPartList().get(0);
        MultiPart cable = sharedTile.getPartList().get(1);
        check(failures, cable instanceof IBundledCablePart, "Second part is a bundled cable, got " + cable);
        CompoundTag idle = request(level, player, shared, cable);
        check(failures, idle.getInt(PART) == 1 && Arrays.equals(idle.getByteArray(BUNDLED), new byte[16]),
                "Unpowered bundled cable reports 16 zero channels, got " + idle);
        byte[] channels = ((IBundledCablePart) cable).getBundledSignal();
        channels[0] = (byte) 255;
        channels[14] = (byte) 128;
        channels[15] = (byte) 17;
        CompoundTag bundled = request(level, player, shared, cable);
        byte[] reported = bundled.getByteArray(BUNDLED);
        check(failures, bundled.getInt(PART) == 1 && !bundled.contains(SIGNAL) && reported.length == 16
                        && (reported[0] & 255) == 255 && (reported[14] & 255) == 128 && (reported[15] & 255) == 17
                        && count(reported) == 3, "Bundled cable reports its three live channels, got " + bundled);
        CompoundTag floor = request(level, player, shared, floorWire);
        check(failures, floor.getInt(PART) == 0 && floor.getInt(SIGNAL) == 255 && !floor.contains(BUNDLED),
                "Red alloy wire on a redstone block in the shared block reports 255, got " + floor);
        nbt.append("shared\t").append(sharedTile.saveWithoutMetadata()).append('\n');

        // Attenuation along a red alloy line fed by a redstone block.
        level.setBlockAndUpdate(new BlockPos(0, 100, 8), Blocks.REDSTONE_BLOCK.defaultBlockState());
        int[] line = new int[3];
        for (int i = 0; i < line.length; i++) {
            BlockPos pos = new BlockPos(1 + i, 100, 8);
            level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
            place(level, player, "projectred_transmission:red_alloy_wire", pos.below(), Direction.UP);
        }
        for (int i = 0; i < line.length; i++) {
            BlockPos pos = new BlockPos(1 + i, 100, 8);
            line[i] = request(level, player, pos, tile(level, pos).getPartList().get(0)).getInt(SIGNAL);
        }
        check(failures, line[0] == 255 && line[1] < line[0] && line[2] < line[1] && line[2] > 0,
                "Red alloy line attenuates from 255, got " + Arrays.toString(line));

        // Insulated and framed wires, powered from a redstone block beside them.
        int[] powered = new int[2];
        String[] kinds = {"projectred_transmission:white_insulated_wire", "projectred_transmission:framed_red_alloy_wire"};
        for (int i = 0; i < kinds.length; i++) {
            BlockPos pos = new BlockPos(8 + 4 * i, 100, 0);
            level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(pos.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            place(level, player, kinds[i], pos.below(), Direction.UP);
            powered[i] = request(level, player, pos, tile(level, pos).getPartList().get(0)).getInt(SIGNAL);
            if (i == 1) nbt.append("framed\t").append(tile(level, pos).saveWithoutMetadata()).append('\n');
        }
        check(failures, powered[0] == 255, "Powered insulated wire reports 255, got " + powered[0]);
        check(failures, powered[1] == 255, "Powered framed red alloy wire reports 255, got " + powered[1]);

        // An unpowered wire still reports a zero reading; a framed bundled cable reports channels.
        BlockPos dead = new BlockPos(20, 100, 0);
        level.setBlockAndUpdate(dead.below(), Blocks.STONE.defaultBlockState());
        place(level, player, "projectred_transmission:red_alloy_wire", dead.below(), Direction.UP);
        CompoundTag zero = request(level, player, dead, tile(level, dead).getPartList().get(0));
        check(failures, zero.contains(SIGNAL) && zero.getInt(SIGNAL) == 0, "Unpowered wire reports 0, got " + zero);

        BlockPos framedCable = new BlockPos(24, 100, 0);
        level.setBlockAndUpdate(framedCable.below(), Blocks.STONE.defaultBlockState());
        place(level, player, "projectred_transmission:neutral_framed_bundled_wire", framedCable.below(), Direction.UP);
        MultiPart framedPart = tile(level, framedCable).getPartList().get(0);
        ((IBundledCablePart) framedPart).getBundledSignal()[4] = (byte) 200;
        CompoundTag framedData = request(level, player, framedCable, framedPart);
        check(failures, (framedData.getByteArray(BUNDLED)[4] & 255) == 200 && count(framedData.getByteArray(BUNDLED)) == 1,
                "Framed bundled cable reports its yellow channel, got " + framedData);

        // A non-wire part gets no wire data.
        BlockPos gate = new BlockPos(28, 100, 0);
        level.setBlockAndUpdate(gate.below(), Blocks.STONE.defaultBlockState());
        place(level, player, "projectred_integration:and_gate", gate.below(), Direction.UP);
        CompoundTag gateData = request(level, player, gate, tile(level, gate).getPartList().get(0));
        check(failures, !gateData.contains(PART) && !gateData.contains(SIGNAL) && !gateData.contains(BUNDLED),
                "AND gate gets no wire data, got " + gateData);

        Files.writeString(Path.of("auram-jadewires-nbt.txt"), nbt);
        // CB answers light-emission queries through getExistingBlockEntity, so a light update for a
        // multipart in a chunk unloading at shutdown waits on that chunk forever. Clear the fixture first.
        for (BlockPos pos : List.of(shared, new BlockPos(1, 100, 8), new BlockPos(2, 100, 8), new BlockPos(3, 100, 8),
                new BlockPos(8, 100, 0), new BlockPos(12, 100, 0), dead, framedCable, gate)) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        long settled = System.nanoTime() + 2_000_000_000L;
        server.managedBlock(() -> System.nanoTime() > settled);
        if (!failures.isEmpty()) throw new AssertionError(failures.size() + " failed: " + String.join(" | ", failures));
        System.out.println("QA_EVT {\"event\":\"projectred-jade\",\"status\":\"pass\",\"details\":\"Jade server data reports the targeted wire's signal and live bundled channels\"}");
    }

    /** Serializes a request as Jade's client does, then runs Jade's server handler. */
    private static CompoundTag request(ServerLevel level, FakePlayer player, BlockPos pos, MultiPart part) {
        Vec3 center = part.getShape(CollisionContext.empty()).bounds().getCenter().add(pos.getX(), pos.getY(), pos.getZ());
        player.moveTo(center.x, center.y + 1, center.z + 3, 180, 20);
        BlockState state = level.getBlockState(pos);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeBoolean(false);
        buf.writeBlockHitResult(new BlockHitResult(center, Direction.UP, pos, false));
        buf.writeVarInt(Block.getId(state));
        buf.writeItem(ItemStack.EMPTY);
        CompoundTag[] response = new CompoundTag[1];
        BlockAccessorImpl.handleRequest(buf, player, Runnable::run, tag -> response[0] = tag);
        if (response[0] == null) throw new AssertionError("Jade returned no server data at " + pos);
        return response[0];
    }

    private static void place(ServerLevel level, FakePlayer player, String id, BlockPos against, Direction face) {
        Item item = ForgeRegistries.ITEMS.getValue(ResourceLocation.parse(id));
        if (item == null || item == net.minecraft.world.item.Items.AIR) throw new AssertionError("Missing item " + id);
        BlockPos target = against.relative(face);
        int before = level.getBlockEntity(target) instanceof TileMultipart tile ? tile.getPartList().size() : 0;
        player.moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 3.5, 180, 30);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        Vec3 hit = Vec3.atCenterOf(against).relative(face, 0.5);
        player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, against, false)));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        int after = level.getBlockEntity(target) instanceof TileMultipart tile ? tile.getPartList().size() : 0;
        if (after != before + 1) throw new AssertionError("Placing " + id + " at " + target + " left " + after + " parts");
    }

    private static TileMultipart tile(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof TileMultipart tile) return tile;
        throw new AssertionError("No multipart tile at " + pos);
    }

    private static int count(byte[] channels) {
        int live = 0;
        for (byte channel : channels) if (channel != 0) live++;
        return live;
    }

    private static void check(List<String> failures, boolean condition, String message) {
        System.out.println("QA_CASE " + (condition ? "PASS " : "FAIL ") + message);
        if (!condition) failures.add(message);
    }
}
