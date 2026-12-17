package art.arcane.auram.smoke;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class ChronosWorkshop {
    private enum Row { OPEN, LOCKED, BLOCKED, FEEDING, EMPTY_STAND, BOTTLES, BREW, SMOKE, CAMPFIRE }
    private record Station(Row row, BlockEntity machine, Container output) {}
    public static final class Cost {
        long calls, nanos;
        public void add(long elapsed) { calls++; nanos += elapsed; }
    }
    private final List<Station> stations = new ArrayList<>();
    private final List<ItemEntity> drops = new ArrayList<>();
    private final Map<Row, Cost> costs = new EnumMap<>(Row.class);
    private final Map<BlockEntity, Cost> byMachine = new IdentityHashMap<>();
    private final List<String> events = new ArrayList<>();
    private final int copies = Integer.getInteger("lab.workshop", 0);
    private static final boolean CENSUS = Boolean.getBoolean("lab.census");
    private final boolean replay = Boolean.getBoolean("lab.workshopReplay");
    private final boolean stagger = Boolean.getBoolean("lab.stagger");
    private final EnumSet<Row> rows = EnumSet.noneOf(Row.class);

    ChronosWorkshop() {
        if (copies < 1 || copies > 256) throw new IllegalArgumentException("lab.workshop must be 1..256");
        String selection = System.getProperty("lab.rows", "all");
        if (selection.equals("all")) rows.addAll(EnumSet.allOf(Row.class));
        else for (String name : selection.split(",", -1)) rows.add(Row.valueOf(name));
    }

    public static Cost cost(ServerLevel world, BlockEntity machine) {
        if (!CENSUS || !world.getServer().isSameThread()) return null;
        var workshop = ChronosLab.workshop();
        return workshop == null ? null : workshop.byMachine.get(machine);
    }

    void probe(ServerLevel world, int tick) {
        var station = stations.get(tick % stations.size());
        var current = world.getBlockEntity(station.machine.getBlockPos());
        if (current != station.machine) throw new AssertionError("Replaced station " + station);
        if (current instanceof Container inventory) inventory.getItem(0).getCount();
    }

    void clear() {
        for (var drop : drops) drop.discard();
        drops.clear();
        stations.clear();
        byMachine.clear();
        costs.clear();
        events.clear();
    }

    void startMeasurement() {
        for (var cost : costs.values()) cost.calls = cost.nanos = 0;
    }

    void reset(ServerLevel world, BlockPos origin) {
        for (var row : rows) {
            for (int index = 0; index < copies; index++) {
                var pos = origin.offset(7 - index % 8 * 2, 32 + row.ordinal() * 4 + index / 64 * 40, index / 8 % 8 * 2 - 8);
                for (var address : List.of(pos, pos.east(), pos.north())) {
                    if (world.getBlockEntity(address) instanceof Container container) container.clearContent();
                    world.removeBlock(address, false);
                }
                var state = switch (row) {
                    case EMPTY_STAND, BOTTLES, BREW -> Blocks.BREWING_STAND.defaultBlockState();
                    case SMOKE -> Blocks.SMOKER.defaultBlockState();
                    case CAMPFIRE -> Blocks.CAMPFIRE.defaultBlockState();
                    default -> Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.EAST);
                };
                world.setBlockAndUpdate(pos, state);
                var machine = world.getBlockEntity(pos);
                Container output = null;
                if (state.is(Blocks.HOPPER)) {
                    world.setBlockAndUpdate(pos.east(), Blocks.BARREL.defaultBlockState());
                    output = (Container) world.getBlockEntity(pos.east());
                    if (row == Row.LOCKED) world.setBlockAndUpdate(pos.north(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                    if (row == Row.BLOCKED || row == Row.FEEDING)
                        ((Container) machine).setItem(0, new ItemStack(Items.CARROT, 64));
                    if (row == Row.BLOCKED) for (int slot = 0; slot < output.getContainerSize(); slot++)
                        output.setItem(slot, new ItemStack(Items.CARROT, 64));
                } else if (row == Row.BOTTLES || row == Row.BREW) {
                    var stand = (Container) machine;
                    stand.setItem(0, PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER));
                    if (row == Row.BREW) {
                        stand.setItem(3, new ItemStack(Items.NETHER_WART));
                        stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));
                    }
                } else if (row == Row.SMOKE) {
                    ((Container) machine).setItem(0, new ItemStack(Items.BEEF, 17));
                    ((Container) machine).setItem(1, new ItemStack(Items.COAL, 26));
                }
                stations.add(new Station(row, machine, output));
                if (CENSUS) byMachine.put(machine, costs.computeIfAbsent(row, ignored -> new Cost()));
            }
        }
    }

    void change(ServerLevel world, int tick) {
        if (tick < 24 || tick > (stagger ? 95 : 64) || !stagger && tick != 24 && tick != 64) return;
        int index = 0;
        for (var station : stations) {
            int local = stagger ? tick - (index++ % 32) : tick;
            if (local != 24 && local != 64) continue;
            var pos = station.machine.getBlockPos();
            switch (station.row) {
                case OPEN -> {
                    var drop = new ItemEntity(world, pos.getX() + .5, pos.getY() + 1.125, pos.getZ() + .5,
                            new ItemStack(Items.CARROT), 0, 0, 0);
                    if (!world.addFreshEntity(drop)) throw new AssertionError("Missing workshop drop");
                    drops.add(drop);
                }
                case BLOCKED -> station.output.getItem(0).shrink(1);
                case LOCKED -> {
                    world.setBlockAndUpdate(pos.north(), (local == 24 ? Blocks.AIR : Blocks.REDSTONE_BLOCK).defaultBlockState());
                    ((Container) station.machine).setItem(0, new ItemStack(Items.CARROT, 4));
                }
                case BOTTLES -> ((Container) station.machine).setItem(0, local == 24 ? ItemStack.EMPTY :
                        PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER));
                default -> { }
            }
        }
    }

    void observe(int tick) {
        if (!replay) return;
        for (var station : stations) {
            var machine = station.machine;
            var state = machine.saveWithoutMetadata();
            events.add(tick + ":" + station.row + ":" + machine.getBlockPos().asLong() + ":" + machine.getBlockState()
                    + ":" + state + ":" + (station.output == null ? "" : station.output.getItem(0).getCount()));
        }
    }

    Map<String, Object> result() {
        var totals = new EnumMap<Row, Integer>(Row.class);
        for (var station : stations) {
            int count = switch (station.row) {
                case CAMPFIRE -> 0;
                case SMOKE -> ((Container) station.machine).getItem(2).getCount();
                case EMPTY_STAND, BOTTLES, BREW -> PotionUtils.getPotion(((Container) station.machine).getItem(0)) == Potions.AWKWARD ? 1 : 0;
                case BLOCKED -> 64 - ((Container) station.machine).getItem(0).getCount();
                default -> station.output.getItem(0).getCount();
            };
            totals.merge(station.row, count, Integer::sum);
        }
        return Map.of("stations", stations.size(), "completed", totals, "costs", costs, "events", events);
    }
}
