package art.arcane.auram.field;

import java.util.Arrays;
import java.util.BitSet;
import java.util.Map;

import static art.arcane.auram.field.VoxelGrid.*;

/** Immutable fine occupancy for a field window. Missing sections behave as solid terrain. */
public record VoxelOccupancy(Position origin, Map<Position, SectionOccupancy> sections) {
    public VoxelOccupancy {
        sections = Map.copyOf(sections);
    }

    public BitSet openBlocks() {
        return openBlocks(VAPOR, origin);
    }

    public BitSet openBlocks(VoxelGrid grid, Position windowOrigin) {
        int side = grid.side();
        BitSet open = new BitSet(grid.cells());
        for (var entry : sections.entrySet()) {
            Position section = entry.getKey();
            SectionOccupancy occupancy = entry.getValue();
            int x0 = section.x() * SECTION - windowOrigin.x();
            int y0 = section.y() * SECTION - windowOrigin.y();
            int z0 = section.z() * SECTION - windowOrigin.z();
            int fromX = Math.max(0, -x0), toX = Math.min(SECTION, side - x0);
            int fromY = Math.max(0, -y0), toY = Math.min(SECTION, side - y0);
            int fromZ = Math.max(0, -z0), toZ = Math.min(SECTION, side - z0);
            if (fromX >= toX || fromY >= toY || fromZ >= toZ) continue;
            int width = toX - fromX;
            int rowMask = (1 << width) - 1;
            for (int z = fromZ; z < toZ; z++) {
                for (int y = fromY; y < toY; y++) {
                    int row = grid.index(x0 + fromX, y0 + y, z0 + z);
                    int available = (occupancy.openRow(y, z) >>> fromX) & rowMask;
                    // Transfer contiguous free spans from the packed 16-block row.
                    while (available != 0) {
                        int first = Integer.numberOfTrailingZeros(available);
                        int end = first + Integer.numberOfTrailingZeros(~(available >>> first));
                        open.set(row + first, row + end);
                        available &= -1 << end;
                    }
                }
            }
        }
        return open;
    }

    public static final class SectionOccupancy {
        private final long[] occupiedWords;
        private final int occupiedHash;

        public SectionOccupancy(BitSet occupied) {
            this.occupiedWords = occupied.toLongArray();
            this.occupiedHash = occupied.hashCode();
        }

        private int openRow(int y, int z) {
            // A section row is 16 bits, so it never crosses a source word boundary.
            int first = SECTIONS.index(0, y, z);
            int word = first >>> 6;
            return word < occupiedWords.length ? (int) ~(occupiedWords[word] >>> (first & 63)) : -1;
        }

        public SectionOccupancy with(int x, int y, int z, boolean blocked) {
            int index = SECTIONS.index(x, y, z);
            if (index < 0) throw new IndexOutOfBoundsException(index);
            int word = index >>> 6;
            long mask = 1L << (index & 63);
            boolean wasBlocked = word < occupiedWords.length && (occupiedWords[word] & mask) != 0;
            if (wasBlocked == blocked) return this;

            BitSet updated = occupied();
            updated.set(index, blocked);
            return new SectionOccupancy(updated);
        }

        public BitSet occupied() {
            return BitSet.valueOf(occupiedWords);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof SectionOccupancy section && Arrays.equals(occupiedWords, section.occupiedWords);
        }

        @Override
        public int hashCode() {
            return occupiedHash;
        }

        @Override
        public String toString() {
            return "SectionOccupancy[occupied=" + occupied() + "]";
        }
    }
}
