package art.arcane.auram.weather;

public enum WeatherRadarLayer {
    OFF("", "off", 0),
    HUMIDITY("H", "humidity", 0xff46d7bb),
    PRESSURE("P", "pressure", 0xffdfa861),
    WIND("W", "wind", 0xffadd0fa),
    PRECIPITATION("R", "precipitation", 0xff7faaff),
    HABOOB("S", "haboob", 0xffdfa66a),
    FLUX("F", "flux", 0xffac55dd);

    public final String letter;
    public final String titleKey;
    public final int accent;

    public boolean available(boolean atum) {
        return switch (this) {
            case HUMIDITY, PRECIPITATION -> !atum;
            case HABOOB -> atum;
            default -> true;
        };
    }

    WeatherRadarLayer(String letter, String key, int accent) {
        this.letter = letter;
        this.titleKey = "auram.map.radar." + key;
        this.accent = accent;
    }
}
