package art.arcane.auram.join;

import art.arcane.auram.Auram;
import art.arcane.auramindex.join.PortableTags;
import art.arcane.auram.mixin.join.ForgeLootModifiersAccessor;
import art.arcane.auram.mixin.join.LootFunctionSequenceAccess;
import art.arcane.auram.mixin.join.LootModifierEntriesAccess;
import art.arcane.auram.mixin.join.LootPredicateSequenceAccess;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.RegistryLayer;
import net.minecraft.tags.TagNetworkSerialization;
import net.minecraft.world.level.storage.loot.LootDataId;
import net.minecraft.world.level.storage.loot.LootDataManager;
import net.minecraft.world.level.storage.loot.LootDataType;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

public final class RockLootFingerprint {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final FileToIdConverter LOOT_MODIFIER_FILES = FileToIdConverter.json("loot_modifiers");
    private static final String SCRIPT_LOOT_ADAPTER = "com.blamejared.crafttweaker.impl.loot.CraftTweakerLootModifierAdapter";

    private RockLootFingerprint() {}

    public static String capture(MinecraftServer server) {
        if (Boolean.getBoolean("auram.rock.disableInputCache")) return null;
        try {
            RockLootFingerprint inputs = new RockLootFingerprint();
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            inputs.addInputs(server, digest);
            return HexFormat.of().formatHex(digest.digest());
        } catch (IOException | RuntimeException | LinkageError failure) {
            LOGGER.info("Auram rock recipe cache inputs unavailable: {}", failure.toString());
            return null;
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private void addInputs(MinecraftServer server, MessageDigest digest) throws IOException {
        add(digest, "auram:rock-inputs/3");
        var level = server.overworld();
        add(digest, Long.toString(level.getSeed()));
        add(digest, level.dimension().location().toString());
        add(digest, level.getDifficulty().getKey());
        ModList.get().getMods().stream().sorted(Comparator.comparing(mod -> mod.getModId()))
                .forEach(mod -> add(digest, mod.getModId() + "=" + mod.getVersion()));

        for (var type : List.of(ModConfig.Type.COMMON, ModConfig.Type.SERVER)) {
            var configs = ConfigTracker.INSTANCE.configSets().getOrDefault(type, Set.of());
            for (var config : configs.stream().sorted(Comparator.comparing(ModConfig::getFileName)).toList()) {
                add(digest, config.getFileName());
                if (config.getConfigData() != null) {
                    add(digest, new TreeMap<>(config.getConfigData().valueMap()).toString());
                }
            }
        }

        Path game = server.getServerDirectory().toPath();
        addScripts(digest, game.resolve("scripts"));
        addScripts(digest, game.resolve("kubejs/server_scripts"));
        addScripts(digest, game.resolve("kubejs/startup_scripts"));

        var mappings = new TreeMap<ResourceLocation, ResourceLocation>();
        Auram.ROCK_ITEM_TO_ORE_BLOCK.forEach((rock, block) ->
                mappings.put(Objects.requireNonNull(ForgeRegistries.ITEMS.getKey(rock)), block.getLootTable()));
        var seen = new HashSet<ResourceLocation>();
        var data = server.getLootData();
        for (var entry : mappings.entrySet()) {
            add(digest, entry.getKey().toString());
            add(digest, entry.getValue().toString());
            addTable(digest, data, entry.getValue(), seen);
        }

        addDefinitions(digest, data, LootDataType.PREDICATE);
        addDefinitions(digest, data, LootDataType.MODIFIER);
        addGlobalModifiers(server, digest);

        var registries = server.registries().getLayer(RegistryLayer.STATIC);
        var tags = TagNetworkSerialization.serializeTagsToNetwork(server.registries());
        add(digest, itemTagFingerprint(registries.registryOrThrow(Registries.ITEM), tags.get(Registries.ITEM)));
        for (var key : List.of(Registries.BLOCK, Registries.FLUID)) {
            add(digest, PortableTags.write(registries.registryOrThrow(key), tags.get(key)));
        }
    }

    private static <T> byte[] itemTagFingerprint(Registry<T> registry, TagNetworkSerialization.NetworkPayload payload) {
        if (payload == null) return PortableTags.write(registry, payload);
        var tags = new HashMap<>(PortableTags.wireMembers(payload));
        tags.replaceAll((id, members) -> {
            // Create builds these wood-cutting recipe ingredients with an unordered HashMultimap.
            if (!"create".equals(id.getNamespace()) || !id.getPath().startsWith("runtime_generated/compat/")) return members;
            var sorted = new IntArrayList(members);
            sorted.sort((int left, int right) ->
                    registry.getKey(registry.byId(left)).compareTo(registry.getKey(registry.byId(right))));
            return sorted;
        });
        return PortableTags.write(registry, tags);
    }

    private static void addGlobalModifiers(MinecraftServer server, MessageDigest digest) throws IOException {
        var manager = (LootModifierEntriesAccess) ForgeLootModifiersAccessor.auram$lootModifiers();
        // Include registered IDs in the same iteration order as Forge's applied modifiers.
        for (var entry : manager.auram$registeredModifiers().entrySet()) {
            var id = entry.getKey();
            var modifier = entry.getValue();
            String implementation = modifier.getClass().getName();
            add(digest, id.toString());
            add(digest, implementation);
            if (SCRIPT_LOOT_ADAPTER.equals(implementation)) {
                // CraftTweaker registers these closures from the scripts already included in addInputs.
                add(digest, "script");
                continue;
            }
            var encoded = IGlobalLootModifier.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE, modifier).result();
            if (encoded.isPresent()) {
                add(digest, "encoded");
                add(digest, encoded.get().toString());
            } else {
                // Some loaded modifiers decode successfully but cannot round-trip through their codec.
                add(digest, "resource");
                try (var resource = server.getResourceManager().open(LOOT_MODIFIER_FILES.idToFile(id))) {
                    add(digest, resource.readAllBytes());
                }
            }
        }
    }

    private static void addTable(MessageDigest digest, LootDataManager data, ResourceLocation id, Set<ResourceLocation> seen) {
        if (!seen.add(id)) return;
        var loot = data.getLootTable(id);
        var json = LootDataType.TABLE.parser().toJsonTree(loot);
        add(digest, id.toString());
        add(digest, json.toString());
        addLinkedTables(digest, data, json, seen);
    }

    private static void addLinkedTables(MessageDigest digest, LootDataManager data, JsonElement element, Set<ResourceLocation> seen) {
        if (element.isJsonObject()) {
            var object = element.getAsJsonObject();
            var type = object.get("type");
            if (type != null && type.isJsonPrimitive() && "minecraft:loot_table".equals(type.getAsString())
                    && object.has("name") && object.get("name").isJsonPrimitive()) {
                var id = ResourceLocation.tryParse(object.get("name").getAsString());
                if (id != null) addTable(digest, data, id, seen);
            }
            object.entrySet().forEach(entry -> addLinkedTables(digest, data, entry.getValue(), seen));
        } else if (element.isJsonArray()) {
            element.getAsJsonArray().forEach(member -> addLinkedTables(digest, data, member, seen));
        }
    }

    private static <T> void addDefinitions(MessageDigest digest, LootDataManager data, LootDataType<T> type) {
        for (var id : data.getKeys(type).stream().sorted().toList()) {
            add(digest, id.toString());
            Object definition = data.getElement(new LootDataId<>(type, id));
            // Top-level JSON arrays become internal sequences with no registered loot type.
            if (definition instanceof LootFunctionSequenceAccess sequence) {
                definition = sequence.auram$functions();
            } else if (definition instanceof LootPredicateSequenceAccess sequence) {
                definition = sequence.auram$terms();
            }
            add(digest, type.parser().toJson(definition));
        }
    }

    private static void addScripts(MessageDigest digest, Path directory) throws IOException {
        if (!Files.isDirectory(directory)) return;
        try (var paths = Files.walk(directory)) {
            for (var path : paths.filter(Files::isRegularFile).sorted().toList()) {
                add(digest, directory.relativize(path).toString());
                add(digest, Files.readAllBytes(path));
            }
        }
    }

    private static void add(MessageDigest digest, String text) {
        add(digest, text.getBytes(StandardCharsets.UTF_8));
    }

    private static void add(MessageDigest digest, byte[] bytes) {
        digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
        digest.update(bytes);
    }
}
