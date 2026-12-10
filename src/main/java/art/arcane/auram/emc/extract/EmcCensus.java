package art.arcane.auram.emc.extract;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootDataType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Bakes the gathering data that EMC hints come from: worldgen block counts per dimension, block drops
 * with the best tools, mob drops with Looting III, mob stats and spawn weights, chest loot,
 * enchantments, foods and ProjectE world transmutations. Runs across server ticks so generated
 * chunks can unload between dimensions.
 */
public final class EmcCensus {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final int LOOT_ROLLS = 48;
    private static EmcCensus running;

    private final MinecraftServer server;
    private final Path dir;
    private final Consumer<String> report;
    private final ArrayDeque<ChunkTask> chunks = new ArrayDeque<>();
    private final Map<ResourceKey<?>, Map<String, Long>> counts = new HashMap<>();
    private final Map<ResourceKey<?>, Integer> sampled = new HashMap<>();
    /** Blocks a player reaches from the open surface without searching underground, per dimension. */
    private final Map<ResourceKey<?>, Map<String, Long>> surface = new HashMap<>();
    /** How deep a surface deposit is counted: what you dig from the top before you are mining, not gathering. */
    static final int SURFACE_DEPTH = 8;
    private final long started = System.currentTimeMillis();
    private ResourceKey<?> current;
    private long dimensionStarted = System.currentTimeMillis();
    private int dimensionsDone;

    private record ChunkTask(ServerLevel level, int x, int z) {
    }

    private EmcCensus(MinecraftServer server, Path dir, Consumer<String> report) {
        this.server = server;
        this.dir = dir;
        this.report = report;
    }

    public static synchronized String start(MinecraftServer server, int patches, int patchSize, Consumer<String> report) throws IOException {
        return start(server, patches, patchSize, true, report);
    }

    /**
     * @param staticData also rewrite block drops, mobs, chests and the other registry-derived files; the worldgen
     *                   pass alone only samples chunks
     */
    public static synchronized String start(MinecraftServer server, int patches, int patchSize, boolean staticData, Consumer<String> report) throws IOException {
        if (running != null) return "EMC census already running";
        Path dir = server.getServerDirectory().toPath().resolve("auram/emc/census");
        Files.createDirectories(dir);
        EmcCensus census = new EmcCensus(server, dir, report);
        if (staticData) census.writeStaticData();
        for (ServerLevel level : server.getAllLevels()) census.plan(level, patches, patchSize);
        running = census;
        return "EMC census started: " + census.chunks.size() + " chunks across " + census.sampled.size() + " dimensions";
    }

    private void plan(ServerLevel level, int patches, int patchSize) {
        Random random = new Random(level.dimension().location().toString().hashCode() * 31L + 7);
        sampled.put(level.dimension(), 0);
        for (int p = 0; p < patches; p++) {
            int cx = p == 0 ? 0 : random.nextInt(1024) - 512;
            int cz = p == 0 ? 0 : random.nextInt(1024) - 512;
            for (int dx = 0; dx < patchSize; dx++) for (int dz = 0; dz < patchSize; dz++) chunks.add(new ChunkTask(level, cx + dx, cz + dz));
        }
    }

    public static final class Ticker {
        @SubscribeEvent
        public void onTick(TickEvent.ServerTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            EmcCensus census = running;
            if (census != null) census.tick();
        }
    }

    private void tick() {
        long budget = System.nanoTime() + 250_000_000L;
        while (!chunks.isEmpty() && System.nanoTime() < budget) {
            ChunkTask task = chunks.poll();
            if (current != task.level().dimension()) nextDimension(task.level().dimension());
            try {
                ChunkAccess chunk = task.level().getChunk(task.x(), task.z(), ChunkStatus.FULL, true);
                Map<String, Long> dim = counts.computeIfAbsent(task.level().dimension(), k -> new HashMap<>());
                for (LevelChunkSection section : chunk.getSections()) {
                    if (section == null || section.hasOnlyAir()) continue;
                    section.getStates().count((state, n) -> {
                        if (!state.isAir()) dim.merge(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), (long) n, Long::sum);
                    });
                }
                surface(task.level(), chunk, surface.computeIfAbsent(task.level().dimension(), k -> new HashMap<>()));
                sampled.merge(task.level().dimension(), 1, Integer::sum);
            } catch (RuntimeException e) {
                sampled.merge(task.level().dimension(), 0, Integer::sum);
            }
        }
        if (chunks.isEmpty()) finish();
    }

    /**
     * Counts, per column, the first solid block under open air and the run of the same block beneath it (up to
     * {@link #SURFACE_DEPTH}). In a dimension with a ceiling the roof is skipped and the first floor under it counts.
     * Volume share alone prices a desert's sand like a rare ore; this is what lets the model see it lying on top.
     */
    private static void surface(ServerLevel level, ChunkAccess chunk, Map<String, Long> out) {
        boolean ceiling = level.dimensionType().hasCeiling();
        int min = level.getMinBuildHeight();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                int baseX = chunk.getPos().getMinBlockX() + x, baseZ = chunk.getPos().getMinBlockZ() + z;
                if (ceiling) {
                    while (y >= min && solid(chunk.getBlockState(pos.set(baseX, y, baseZ)))) y--;
                }
                while (y >= min && !solid(chunk.getBlockState(pos.set(baseX, y, baseZ)))) y--;
                if (y < min) continue;
                BlockState top = chunk.getBlockState(pos.set(baseX, y, baseZ));
                int run = 0;
                while (run < SURFACE_DEPTH && y - run >= min && chunk.getBlockState(pos.set(baseX, y - run, baseZ)).getBlock() == top.getBlock()) run++;
                out.merge(BuiltInRegistries.BLOCK.getKey(top.getBlock()).toString(), (long) run, Long::sum);
            }
        }
    }

    @SuppressWarnings("deprecation")
    private static boolean solid(BlockState state) {
        return !state.isAir() && state.getFluidState().isEmpty() && state.blocksMotion();
    }

    /** Logs the dimension just finished and saves the counts so far, so a long census can be read mid-run. */
    private void nextDimension(ResourceKey<?> next) {
        if (current != null) {
            dimensionsDone++;
            report.accept(String.format("EMC census dimension %s: %d chunks in %ds (%d/%d done, %d chunks left)",
                    current.location(), sampled.getOrDefault(current, 0), (System.currentTimeMillis() - dimensionStarted) / 1000,
                    dimensionsDone, sampled.size(), chunks.size() + 1));
            try {
                writeWorldgen();
            } catch (IOException e) {
                report.accept("EMC census could not save partial worldgen: " + e);
            }
        }
        current = next;
        dimensionStarted = System.currentTimeMillis();
    }

    private void finish() {
        running = null;
        try {
            if (current != null) report.accept(String.format("EMC census dimension %s: %d chunks in %ds",
                    current.location(), sampled.getOrDefault(current, 0), (System.currentTimeMillis() - dimensionStarted) / 1000));
            writeWorldgen();
            report.accept("EMC census complete in " + (System.currentTimeMillis() - started) / 1000 + "s");
        } catch (IOException e) {
            report.accept("EMC census failed: " + e);
        }
    }

    private void writeWorldgen() throws IOException {
        {
            JsonObject root = new JsonObject();
            for (Map.Entry<ResourceKey<?>, Integer> e : sampled.entrySet()) {
                JsonObject dim = new JsonObject();
                dim.addProperty("chunks", e.getValue());
                JsonObject c = new JsonObject();
                new TreeMap<>(counts.getOrDefault(e.getKey(), Map.of())).forEach(c::addProperty);
                dim.add("counts", c);
                JsonObject top = new JsonObject();
                new TreeMap<>(surface.getOrDefault(e.getKey(), Map.of())).forEach(top::addProperty);
                dim.add("surface", top);
                dim.addProperty("surfaceDepth", SURFACE_DEPTH);
                root.add(e.getKey().location().toString(), dim);
            }
            Files.writeString(dir.resolve("worldgen.json"), GSON.toJson(root), StandardCharsets.UTF_8);
        }
    }

    // ---- static data ---------------------------------------------------------------------------------------------

    private void writeStaticData() throws IOException {
        ServerLevel overworld = server.overworld();
        writeBlockDrops(overworld);
        writeEntities(overworld);
        writeChests(overworld);
        writeEnchantments();
        writeFoods();
        writeTransmutations();
        writeEnergy();
    }

    /** Generator facts read from the pack's real configs, so energy prices follow what players get. */
    private void writeEnergy() throws IOException {
        JsonObject energy = new JsonObject();
        Path enderio = server.getServerDirectory().toPath().resolve("config/enderio/machines-common.toml");
        if (Files.exists(enderio)) {
            String text = Files.readString(enderio, StandardCharsets.UTF_8);
            int section = text.indexOf("[energy.stirlingGenerator]");
            if (section >= 0) {
                String body = text.substring(section, Math.min(text.length(), section + 1200));
                JsonObject stirling = new JsonObject();
                for (String key : List.of("burnSpeed", "fuelEfficiencyBase", "generation")) {
                    var m = java.util.regex.Pattern.compile("(?m)^\\s*" + key + "\\s*=\\s*([0-9.]+)").matcher(body);
                    if (m.find()) stirling.addProperty(key, Double.parseDouble(m.group(1)));
                }
                energy.add("enderio_stirling", stirling);
            }
        }
        Files.writeString(dir.resolve("energy.json"), GSON.toJson(energy), StandardCharsets.UTF_8);
    }

    private static ItemStack tool(Item item, Enchantment enchantment, int level) {
        ItemStack stack = new ItemStack(item);
        if (enchantment != null) stack.enchant(enchantment, level);
        return stack;
    }

    private void writeBlockDrops(ServerLevel level) throws IOException {
        List<ItemStack> tools = List.of(
                tool(Items.NETHERITE_PICKAXE, Enchantments.BLOCK_FORTUNE, 3),
                tool(Items.NETHERITE_AXE, Enchantments.BLOCK_FORTUNE, 3),
                tool(Items.NETHERITE_SHOVEL, Enchantments.BLOCK_FORTUNE, 3),
                tool(Items.NETHERITE_HOE, Enchantments.BLOCK_FORTUNE, 3),
                tool(Items.SHEARS, null, 0),
                tool(Items.NETHERITE_SWORD, Enchantments.BLOCK_FORTUNE, 3),
                tool(Items.NETHERITE_PICKAXE, Enchantments.SILK_TOUCH, 1),
                tool(Items.NETHERITE_AXE, Enchantments.SILK_TOUCH, 1),
                tool(Items.NETHERITE_SHOVEL, Enchantments.SILK_TOUCH, 1),
                tool(Items.NETHERITE_HOE, Enchantments.SILK_TOUCH, 1));
        try (var out = Files.newBufferedWriter(dir.resolve("block-drops.jsonl"), StandardCharsets.UTF_8)) {
            for (Block block : BuiltInRegistries.BLOCK) {
                BlockState state = block.defaultBlockState();
                if (state.isAir()) continue;
                JsonObject row = new JsonObject();
                row.addProperty("block", BuiltInRegistries.BLOCK.getKey(block).toString());
                Item item = block.asItem();
                if (item != Items.AIR) row.addProperty("item", BuiltInRegistries.ITEM.getKey(item).toString());
                JsonArray variants = new JsonArray();
                for (ItemStack tool : tools) {
                    if (state.requiresCorrectToolForDrops() && !tool.isCorrectToolForDrops(state)) continue;
                    Map<String, Double> drops;
                    try {
                        // Most blocks drop the same thing every time: 8 rolls settle those, the rest get the full sample.
                        Map<String, Double> quick = blockRolls(level, state, tool, 8);
                        drops = quick.values().stream().allMatch(v -> v == Math.rint(v)) ? quick : blockRolls(level, state, tool, LOOT_ROLLS);
                    } catch (RuntimeException | LinkageError e) {
                        continue;
                    }
                    JsonObject variant = new JsonObject();
                    variant.addProperty("tool", BuiltInRegistries.ITEM.getKey(tool.getItem()).toString()
                            + (tool.getEnchantmentLevel(Enchantments.SILK_TOUCH) > 0 ? "+silk" : ""));
                    JsonObject d = new JsonObject();
                    drops.forEach(d::addProperty);
                    variant.add("drops", d);
                    variants.add(variant);
                }
                row.add("variants", variants);
                row.addProperty("hardness", state.getDestroySpeed(level, BlockPos.ZERO));
                out.write(GSON.toJson(row));
                out.newLine();
            }
        }
    }

    private static Map<String, Double> blockRolls(ServerLevel level, BlockState state, ItemStack tool, int rolls) {
        Map<String, Double> drops = new TreeMap<>();
        for (int i = 0; i < rolls; i++) {
            LootParams.Builder params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(BlockPos.ZERO))
                    .withParameter(LootContextParams.TOOL, tool.copy())
                    .withOptionalParameter(LootContextParams.BLOCK_ENTITY, null);
            for (ItemStack drop : state.getDrops(params)) {
                if (!drop.isEmpty()) drops.merge(key(drop), drop.getCount() / (double) rolls, Double::sum);
            }
        }
        return drops;
    }

    private static String key(ItemStack stack) {
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return stack.hasTag() && stack.getTag().size() > 0 && !(stack.getTag().size() == 1 && stack.getTag().contains("Damage")) ? id + "{nbt}" : id;
    }

    private void writeEntities(ServerLevel level) throws IOException {
        Map<String, Map<String, double[]>> spawn = new TreeMap<>();
        for (ServerLevel l : server.getAllLevels()) {
            String dim = l.dimension().location().toString();
            var biomes = l.getChunkSource().getGenerator().getBiomeSource().possibleBiomes();
            for (var holder : biomes) {
                Biome biome = holder.value();
                for (MobCategory category : MobCategory.values()) {
                    var mobs = biome.getMobSettings().getMobs(category).unwrap();
                    int total = 0;
                    for (var data : mobs) total += data.getWeight().asInt();
                    if (total <= 0) continue;
                    for (var data : mobs) {
                        String type = BuiltInRegistries.ENTITY_TYPE.getKey(data.type).toString();
                        double[] acc = spawn.computeIfAbsent(type, k -> new TreeMap<>()).computeIfAbsent(dim, k -> new double[2]);
                        acc[0] += data.getWeight().asInt() / (double) total;
                    }
                }
            }
            for (Map<String, double[]> perType : spawn.values()) {
                double[] acc = perType.get(dim);
                if (acc != null) acc[1] = biomes.size();
            }
        }
        var fake = FakePlayerFactory.getMinecraft(level);
        fake.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, tool(Items.NETHERITE_SWORD, Enchantments.MOB_LOOTING, 3));
        try (var out = Files.newBufferedWriter(dir.resolve("entities.jsonl"), StandardCharsets.UTF_8)) {
            for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
                String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
                JsonObject row = new JsonObject();
                row.addProperty("id", id);
                row.addProperty("category", type.getCategory().getName());
                var attributes = DefaultAttributes.hasSupplier(type) ? DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) type) : null;
                if (attributes != null) {
                    if (attributes.hasAttribute(Attributes.MAX_HEALTH)) row.addProperty("health", attributes.getBaseValue(Attributes.MAX_HEALTH));
                    if (attributes.hasAttribute(Attributes.ATTACK_DAMAGE)) row.addProperty("attack", attributes.getBaseValue(Attributes.ATTACK_DAMAGE));
                    if (attributes.hasAttribute(Attributes.ARMOR)) row.addProperty("armor", attributes.getBaseValue(Attributes.ARMOR));
                }
                Map<String, double[]> spawns = spawn.get(id);
                if (spawns != null) {
                    JsonObject s = new JsonObject();
                    spawns.forEach((dim, acc) -> s.addProperty(dim, acc[1] > 0 ? acc[0] / acc[1] : 0));
                    row.add("spawnShare", s);
                }
                ResourceLocation tableId = type.getDefaultLootTable();
                LootTable table = server.getLootData().getLootTable(tableId);
                if (table != LootTable.EMPTY && attributes != null) {
                    Map<String, Double> drops = new TreeMap<>();
                    try {
                        Entity entity = type.create(level);
                        if (entity != null) {
                            entity.moveTo(0, 64, 0);
                            for (int i = 0; i < LOOT_ROLLS; i++) {
                                LootParams params = new LootParams.Builder(level)
                                        .withParameter(LootContextParams.THIS_ENTITY, entity)
                                        .withParameter(LootContextParams.ORIGIN, entity.position())
                                        .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().playerAttack(fake))
                                        .withOptionalParameter(LootContextParams.KILLER_ENTITY, fake)
                                        .withOptionalParameter(LootContextParams.DIRECT_KILLER_ENTITY, fake)
                                        .withParameter(LootContextParams.LAST_DAMAGE_PLAYER, fake)
                                        .withLuck(0)
                                        .create(LootContextParamSets.ENTITY);
                                for (ItemStack drop : table.getRandomItems(params)) {
                                    if (!drop.isEmpty()) drops.merge(key(drop), drop.getCount() / (double) LOOT_ROLLS, Double::sum);
                                }
                            }
                            entity.discard();
                        }
                    } catch (RuntimeException | LinkageError e) {
                        row.addProperty("lootError", e.getClass().getSimpleName());
                    }
                    JsonObject d = new JsonObject();
                    drops.forEach(d::addProperty);
                    row.add("drops", d);
                }
                out.write(GSON.toJson(row));
                out.newLine();
            }
        }
    }

    private void writeChests(ServerLevel level) throws IOException {
        try (var out = Files.newBufferedWriter(dir.resolve("chests.jsonl"), StandardCharsets.UTF_8)) {
            for (ResourceLocation id : server.getLootData().getKeys(LootDataType.TABLE)) {
                if (!id.getPath().startsWith("chests/")) continue;
                LootTable table = server.getLootData().getLootTable(id);
                Map<String, Double> items = new TreeMap<>();
                try {
                    for (int i = 0; i < LOOT_ROLLS; i++) {
                        LootParams params = new LootParams.Builder(level)
                                .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                                .create(LootContextParamSets.CHEST);
                        for (ItemStack stack : table.getRandomItems(params)) {
                            if (!stack.isEmpty()) items.merge(key(stack), stack.getCount() / (double) LOOT_ROLLS, Double::sum);
                        }
                    }
                } catch (RuntimeException e) {
                    continue;
                }
                JsonObject row = new JsonObject();
                row.addProperty("table", id.toString());
                JsonObject d = new JsonObject();
                items.forEach(d::addProperty);
                row.add("items", d);
                out.write(GSON.toJson(row));
                out.newLine();
            }
        }
    }

    private void writeEnchantments() throws IOException {
        JsonArray all = new JsonArray();
        for (Enchantment enchantment : BuiltInRegistries.ENCHANTMENT) {
            JsonObject row = new JsonObject();
            row.addProperty("id", BuiltInRegistries.ENCHANTMENT.getKey(enchantment).toString());
            row.addProperty("weight", enchantment.getRarity().getWeight());
            row.addProperty("maxLevel", enchantment.getMaxLevel());
            row.addProperty("minLevel", enchantment.getMinLevel());
            row.addProperty("treasure", enchantment.isTreasureOnly());
            row.addProperty("discoverable", enchantment.isDiscoverable());
            row.addProperty("tradeable", enchantment.isTradeable());
            JsonArray costs = new JsonArray();
            for (int l = enchantment.getMinLevel(); l <= enchantment.getMaxLevel(); l++) {
                JsonArray c = new JsonArray();
                c.add(enchantment.getMinCost(l));
                c.add(enchantment.getMaxCost(l));
                costs.add(c);
            }
            row.add("costs", costs);
            JsonArray incompatible = new JsonArray();
            for (Enchantment other : BuiltInRegistries.ENCHANTMENT) {
                if (other != enchantment && !enchantment.isCompatibleWith(other)) incompatible.add(BuiltInRegistries.ENCHANTMENT.getKey(other).toString());
            }
            row.add("incompatible", incompatible);
            row.addProperty("books", enchantment.isAllowedOnBooks());
            all.add(row);
        }
        Files.writeString(dir.resolve("enchantments.json"), GSON.toJson(all), StandardCharsets.UTF_8);
    }

    private void writeFoods() throws IOException {
        JsonObject foods = new JsonObject();
        for (Item item : BuiltInRegistries.ITEM) {
            var food = item.getFoodProperties(new ItemStack(item), null);
            if (food == null) continue;
            JsonArray f = new JsonArray();
            f.add(food.getNutrition());
            f.add(food.getSaturationModifier());
            foods.add(BuiltInRegistries.ITEM.getKey(item).toString(), f);
        }
        Files.writeString(dir.resolve("foods.json"), GSON.toJson(foods), StandardCharsets.UTF_8);
    }

    private void writeTransmutations() throws IOException {
        JsonArray all = new JsonArray();
        try {
            for (var entry : moze_intel.projecte.utils.WorldTransmutations.getWorldTransmutations()) {
                JsonObject row = new JsonObject();
                row.addProperty("origin", BuiltInRegistries.BLOCK.getKey(entry.origin().getBlock()).toString());
                row.addProperty("result", BuiltInRegistries.BLOCK.getKey(entry.result().getBlock()).toString());
                if (entry.altResult() != null) row.addProperty("alt", BuiltInRegistries.BLOCK.getKey(entry.altResult().getBlock()).toString());
                all.add(row);
            }
        } catch (LinkageError ignored) {
            // ProjectE absent: no world transmutation edges.
        }
        Files.writeString(dir.resolve("transmutations.json"), GSON.toJson(all), StandardCharsets.UTF_8);
    }
}
