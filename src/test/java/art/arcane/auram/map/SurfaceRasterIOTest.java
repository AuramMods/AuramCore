package art.arcane.auram.map;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.util.Arrays;
import java.util.Random;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class SurfaceRasterIOTest {
    @Test
    public void batchedPixelsUseTheExistingByteOrderAndLeaveFollowingFieldsInPlace() throws Exception {
        int[] colors = new Random(7L).ints(2049).toArray();
        var bulk = new ByteArrayOutputStream();
        var output = new DataOutputStream(bulk);
        var raster = new SurfaceRasterIO();
        raster.write(output, colors, 0, 2049);
        output.writeInt(123);

        var original = new ByteArrayOutputStream();
        var oldOutput = new DataOutputStream(original);
        for (int color : colors) oldOutput.writeInt(color);
        oldOutput.writeInt(123);
        assertArrayEquals(original.toByteArray(), bulk.toByteArray());

        int[] result = new int[colors.length + 2];
        var input = new DataInputStream(new ByteArrayInputStream(original.toByteArray()));
        raster.read(input, result, 1, colors.length);
        assertArrayEquals(colors, Arrays.copyOfRange(result, 1, result.length - 1));
        assertEquals(0, result[0]);
        assertEquals(0, result[result.length - 1]);
        assertEquals(123, input.readInt());
    }

    @Test
    public void truncatedBatchesFailLikeIndividualInts() {
        var input = new DataInputStream(new ByteArrayInputStream(new byte[4099]));
        assertThrows(EOFException.class, () -> new SurfaceRasterIO().read(input, new int[1025], 0, 1025));
    }
}
