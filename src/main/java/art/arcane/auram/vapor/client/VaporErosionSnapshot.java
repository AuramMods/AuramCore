package art.arcane.auram.vapor.client;

import art.arcane.auram.field.VoxelGrid.Position;

import java.util.BitSet;
import java.util.function.Predicate;

import static art.arcane.auram.field.VoxelGrid.SECTION;
import static art.arcane.auram.vapor.client.VaporVolume.Erosion.SHIFT;
import static art.arcane.auram.vapor.client.VaporVolume.Erosion.SIDE_SAMPLES;
import static art.arcane.auram.vapor.client.VaporVolume.Erosion.sampleOffset;

/** Immutable atmosphere inputs. All live world reads finish before the worker sees the snapshot. */
final class VaporErosionSnapshot {
    private static final byte ABSENT = 1;
    private static final byte PRESENT = 2;

    interface ColumnHeight {
        int at(int x, int z);
    }

    interface Precipitation {
        boolean at(int x, int y, int z);
    }

    private final VaporAtmosphere atmosphere;
    private final VaporAtmosphere.Sample weather;
    private final Position origin;
    private final BitSet rainySamples;

    private VaporErosionSnapshot(VaporAtmosphere atmosphere, VaporAtmosphere.Sample weather,
                                 Position origin, BitSet rainySamples) {
        this.atmosphere = atmosphere;
        this.weather = weather;
        this.origin = origin;
        this.rainySamples = rainySamples;
    }

    static VaporErosionSnapshot capture(VaporAtmosphere atmosphere, VaporAtmosphere.Sample weather, Position origin,
                                        Predicate<Position> hasSection, ColumnHeight height, Precipitation precipitation) {
        if (weather == null || weather.clear()) return null;
        BitSet rainySamples = weather.rain() > 0.0f
                ? captureRain(origin, hasSection, height, precipitation) : null;
        return new VaporErosionSnapshot(atmosphere, weather, origin, rainySamples);
    }

    private static BitSet captureRain(Position origin, Predicate<Position> hasSection,
                                      ColumnHeight height, Precipitation precipitation) {
        var result = new BitSet(SIDE_SAMPLES * SIDE_SAMPLES * SIDE_SAMPLES);
        int firstSectionX = sampleSection(origin.x(), 0);
        int firstSectionY = sampleSection(origin.y(), 0);
        int firstSectionZ = sampleSection(origin.z(), 0);
        int sectionsX = sampleSection(origin.x(), SIDE_SAMPLES - 1) - firstSectionX + 1;
        int sectionsY = sampleSection(origin.y(), SIDE_SAMPLES - 1) - firstSectionY + 1;
        int sectionsZ = sampleSection(origin.z(), SIDE_SAMPLES - 1) - firstSectionZ + 1;
        // Several sample columns share one section column. The live map stays
        // on the client thread, and this cache lives only for this capture.
        byte[] sectionPresence = new byte[sectionsX * sectionsY * sectionsZ];
        for (int z = 0; z < SIDE_SAMPLES; z++) {
            int worldZ = origin.z() + sampleOffset(z);
            int sectionZ = Math.floorDiv(worldZ, SECTION);
            int sectionRow = (sectionZ - firstSectionZ) * sectionsX;
            for (int x = 0; x < SIDE_SAMPLES; x++) {
                int worldX = origin.x() + sampleOffset(x);
                int sectionX = Math.floorDiv(worldX, SECTION);
                int sectionColumn = (sectionRow + sectionX - firstSectionX) * sectionsY;
                int lastSectionY = Integer.MIN_VALUE;
                int lastBiomeY = Integer.MIN_VALUE;
                int surface = 0;
                boolean loaded = false;
                boolean hasSurface = false;
                boolean rainy = false;
                for (int y = 0; y < SIDE_SAMPLES; y++) {
                    int worldY = origin.y() + sampleOffset(y);
                    int sectionY = Math.floorDiv(worldY, SECTION);
                    if (sectionY != lastSectionY) {
                        int slot = sectionColumn + sectionY - firstSectionY;
                        byte presence = sectionPresence[slot];
                        if (presence == 0) {
                            presence = hasSection.test(new Position(sectionX, sectionY, sectionZ)) ? PRESENT : ABSENT;
                            sectionPresence[slot] = presence;
                        }
                        loaded = presence == PRESENT;
                        lastSectionY = sectionY;
                    }
                    if (!loaded) continue;
                    if (!hasSurface) {
                        surface = height.at(worldX, worldZ);
                        hasSurface = true;
                    }
                    // Underground and covered cells retain the precipitation of the exact surface biome.
                    int biomeY = Math.max(worldY, surface);
                    if (biomeY != lastBiomeY) {
                        rainy = precipitation.at(worldX, biomeY, worldZ);
                        lastBiomeY = biomeY;
                    }
                    if (rainy) result.set(index(x, y, z));
                }
            }
        }
        return result;
    }

    private static int sampleSection(int origin, int sample) {
        return Math.floorDiv(origin + sampleOffset(sample), SECTION);
    }

    VaporVolume.Erosion resolve() {
        return VaporVolume.Erosion.sample((x, y, z) -> this.atmosphere.lingering(this.weather,
                this.origin.x() + x, this.origin.y() + y, this.origin.z() + z,
                this.rainySamples != null && this.rainySamples.get(index(x >> SHIFT, y >> SHIFT, z >> SHIFT))));
    }

    private static int index(int x, int y, int z) {
        return x + SIDE_SAMPLES * (y + SIDE_SAMPLES * z);
    }
}
