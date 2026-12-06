package art.arcane.auram.weather.client;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

public final class AtmosphereStreamSmoke {
    public static void main(String[] arguments) throws Exception {
        if (arguments.length == 0) throw new IllegalArgumentException("Pass the paths to the atmosphere OGGs.");
        for (var argument : arguments) {
            Path file = Path.of(argument);
            boolean mono = file.getFileName().toString().contains("thunder");
            for (double start : new double[]{0.13, 0.61, 0.9999}) {
                check(file, mono, start);
            }
            System.out.println("Verified PCM across stream buffers and loop wrap: " + file.getFileName());
        }
    }

    private static void check(Path file, boolean mono, double start) throws Exception {
        try (var contiguousInput = Files.newInputStream(file);
             var streamedInput = Files.newInputStream(file);
             var contiguous = AtmosphereStream.open(contiguousInput, null, mono, true, start);
             var streamed = AtmosphereStream.open(streamedInput, null, mono, true, start)) {
            int blockBytes = (int) contiguous.getFormat().getFrameRate() * contiguous.getFormat().getFrameSize();
            byte[] expected = new byte[blockBytes * 6];
            contiguous.read(expected.length).get(expected);
            byte[] actual = new byte[expected.length];
            for (int block = 0; block < 6; block++) streamed.read(blockBytes).get(actual, block * blockBytes, blockBytes);
            int mismatch = Arrays.mismatch(expected, actual);
            if (mismatch >= 0) {
                throw new AssertionError(file.getFileName() + " at seek " + start + ", PCM mismatch at byte " + mismatch);
            }
        }
    }
}
