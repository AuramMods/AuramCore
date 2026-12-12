package art.arcane.auram.client.audio;

public record WorkerTiming(double averageMillis, long sleepMillis) {
    public String describe(String name) {
        String timing = "%s:%7.3fms (idle for %dmsecs)".formatted(name, averageMillis, Math.max(0L, sleepMillis));
        return sleepMillis < 0 ? timing + "; running behind %dms".formatted(Math.abs(sleepMillis)) : timing;
    }
}
