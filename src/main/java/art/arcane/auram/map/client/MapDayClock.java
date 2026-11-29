package art.arcane.auram.map.client;

final class MapDayClock {
    private static final double MAX_TICK_CORRECTION = 0.25;
    private static final double CORRECTION_WINDOW = 80;

    private boolean advancing;
    private long previousGameTime;
    private long previousDayTime;
    private double predictedDay;

    void reset() {
        advancing = false;
    }

    long tick(long gameTime, long dayTime, boolean daylightCycle) {
        // A lagged time packet moves both vanilla clocks together. A time command
        // or an altered time rate moves the day clock independently.
        if (!advancing || !daylightCycle || dayTime - previousDayTime != gameTime - previousGameTime) {
            predictedDay = dayTime;
        } else {
            double next = predictedDay + 1;
            double error = (dayTime - next) / CORRECTION_WINDOW;
            predictedDay = next + Math.max(-MAX_TICK_CORRECTION, Math.min(MAX_TICK_CORRECTION, error));
        }
        advancing = daylightCycle;
        previousGameTime = gameTime;
        previousDayTime = dayTime;
        return Math.round(predictedDay);
    }

    static float brightness(float sunAngle) {
        double daylight = 0.5 + 2 * Math.cos(sunAngle * (2 * Math.PI));
        return 0.46F + 0.54F * (float) Math.max(0, Math.min(1, daylight));
    }
}
