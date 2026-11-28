package art.arcane.auram.weather;

import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** Read-only adapter for Voxy's optional saved LOD0 terrain. Used by the weather worker. */
final class VoxyWeatherBaseline implements AutoCloseable {
    private static final int BIOME_TYPE = 2;
    private static final int BIOME_LIMIT = 512;
    private static final int SECTION_CACHE = 48;
    private static final int[][] SAMPLES = {{4, 4}, {4, 12}, {12, 4}, {12, 12}};

    private final Path path;
    private final int minY;
    private final int maxY;
    private final Map<ResourceLocation, Biome.ClimateSettings> climate;
    private final Method open;
    private final Method hasColumn;
    private final Method read;
    private final Method idMappings;
    private final Method sectionId;
    private final Method sectionOf;
    private final Method voxelsOf;
    private final Method coverageOf;
    private final Method known;
    private final Method blockId;
    private final Method biomeId;
    private final Map<Long, Section> sections = new LinkedHashMap<>(16, 0.75f, true);
    private final Biome.ClimateSettings[] biomeMappings = new Biome.ClimateSettings[BIOME_LIMIT];
    private AutoCloseable database;

    private record Section(long[] voxels, Object coverage) {}

    private VoxyWeatherBaseline(Path path, int minY, int maxY, Map<ResourceLocation, Biome.ClimateSettings> climate)
            throws ReflectiveOperationException {
        this.path = path;
        this.minY = minY;
        this.maxY = maxY;
        this.climate = climate;
        ClassLoader loader = VoxyWeatherBaseline.class.getClassLoader();
        String common = "me.cortex.voxy.common.";
        Class<?> storage = Class.forName(common + "config.section.LodSectionStorage", false, loader);
        Class<?> revision = Class.forName(storage.getName() + "$Revision", false, loader);
        Class<?> world = Class.forName(common + "world.WorldEngine", false, loader);
        Class<?> snapshot = Class.forName(common + "world.LodSectionSnapshot", false, loader);
        Class<?> coverage = Class.forName(common + "world.SurfaceDataCoverage", false, loader);
        Class<?> mapper = Class.forName(common + "world.other.Mapper", false, loader);
        open = storage.getMethod("openReadOnly", Path.class);
        hasColumn = storage.getMethod("hasColumn", long.class);
        read = storage.getMethod("read", long.class);
        idMappings = storage.getMethod("getIdMappingsData");
        sectionId = world.getMethod("getWorldSectionId", int.class, int.class, int.class, int.class);
        sectionOf = revision.getMethod("section");
        voxelsOf = snapshot.getMethod("voxels");
        coverageOf = snapshot.getMethod("coverage");
        known = coverage.getMethod("isKnownVoxel", int.class);
        blockId = mapper.getMethod("getBlockId", long.class);
        biomeId = mapper.getMethod("getBiomeId", long.class);
    }

    static VoxyWeatherBaseline discover(Path path, int minY, int maxY,
                                        Map<ResourceLocation, Biome.ClimateSettings> climate) {
        try {
            return new VoxyWeatherBaseline(path, minY, maxY, climate);
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return null;
        }
    }

    boolean ready() throws IOException {
        if (database == null && Files.isRegularFile(path)) {
            try {
                database = (AutoCloseable) open.invoke(null, path);
                loadBiomeMappings();
            } catch (ReflectiveOperationException ex) {
                throw new IOException("Opening saved Voxy terrain", ex);
            }
        }
        return database != null;
    }

    private void loadBiomeMappings() throws ReflectiveOperationException, IOException {
        Map<?, ?> mappings = (Map<?, ?>) idMappings.invoke(database);
        for (var entry : mappings.entrySet()) {
            int key = (Integer) entry.getKey();
            int index = key & ((1 << 30) - 1);
            if (key >>> 30 == BIOME_TYPE && index < biomeMappings.length && biomeMappings[index] == null) {
                var tag = NbtIo.readCompressed(new ByteArrayInputStream((byte[]) entry.getValue()));
                biomeMappings[index] = climate.get(ResourceLocation.tryParse(tag.getString("biome_id")));
            }
        }
    }

    WeatherClimate readColumn(int chunkX, int chunkZ) throws IOException {
        try {
            long chunk = Integer.toUnsignedLong(chunkX) | (long) chunkZ << 32;
            if (!(boolean) hasColumn.invoke(database, chunk)) {
                return null;
            }
            long[] packed = new long[SAMPLES.length];
            for (int yTile = (maxY - 1) >> 5; yTile >= (minY >> 5); yTile--) {
                Section section = section(chunkX >> 1, yTile, chunkZ >> 1);
                if (section == null) {
                    continue;
                }
                for (int point = 0; point < SAMPLES.length; point++) {
                    if (packed[point] != 0) {
                        continue;
                    }
                    int x = (chunkX & 1) * 16 + SAMPLES[point][0];
                    int z = (chunkZ & 1) * 16 + SAMPLES[point][1];
                    for (int localY = 31; localY >= 0; localY--) {
                        int index = localY << 10 | z << 5 | x;
                        long voxel = section.voxels[index];
                        if (voxel == 0 || (int) blockId.invoke(null, voxel) == 0) {
                            continue;
                        }
                        if (!(boolean) known.invoke(section.coverage, index)) {
                            return null;
                        }
                        int biome = (int) biomeId.invoke(null, voxel);
                        var properties = biomeMappings[biome];
                        if (properties == null) {
                            loadBiomeMappings();
                            properties = biomeMappings[biome];
                        }
                        if (properties == null) {
                            return null;
                        }
                        packed[point] = WeatherClimate.pack((yTile << 5) + localY, properties.downfall(),
                                properties.temperature(), properties.hasPrecipitation());
                        break;
                    }
                }
                if (packed[0] != 0 && packed[1] != 0 && packed[2] != 0 && packed[3] != 0) {
                    return new WeatherClimate(packed[0], packed[1], packed[2], packed[3]);
                }
            }
            return null;
        } catch (ReflectiveOperationException ex) {
            throw new IOException("Reading saved Voxy terrain", ex);
        }
    }

    private Section section(int x, int y, int z) throws ReflectiveOperationException {
        long key = (long) sectionId.invoke(null, 0, x, y, z);
        if (sections.containsKey(key)) {
            return sections.get(key);
        }
        Object revision = read.invoke(database, key);
        Section result = null;
        if (revision != null) {
            Object section = sectionOf.invoke(revision);
            result = new Section((long[]) voxelsOf.invoke(section), coverageOf.invoke(section));
            sections.put(key, result);
            if (sections.size() > SECTION_CACHE) {
                sections.remove(sections.keySet().iterator().next());
            }
        }
        return result;
    }

    @Override
    public void close() throws IOException {
        if (database != null) {
            try {
                database.close();
            } catch (Exception ex) {
                throw new IOException("Closing saved Voxy terrain", ex);
            }
        }
    }
}
