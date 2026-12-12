package art.arcane.auram.vapor.client;
final class MaskTrial {
    private static long next;
    private static String value = "stock";
    static synchronized String mode() {
        long now = System.nanoTime();
        if (now >= next) {
            next = now + 500_000_000L;
            var file = java.nio.file.Path.of("bliss-vapor-input");
            try {value = java.nio.file.Files.exists(file) ? java.nio.file.Files.readString(file).trim() : "stock";}
            catch (java.io.IOException e) {throw new IllegalStateException(e);}
        }
        return value;
    }
}
