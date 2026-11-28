package art.arcane.auram.weather;

public enum WeatherRadarLayer {
    OFF("", "off", 0),
    HUMIDITY("H", "humidity", 0xff46d7bb),
    PRESSURE("P", "pressure", 0xffdfa861),
    WIND("W", "wind", 0xffadd0fa),
    PRECIPITATION("R", "precipitation", 0xff7faaff);

    public final String letter;
    public final String titleKey;
    public final int accent;

    WeatherRadarLayer(String letter, String key, int accent) {
        this.letter = letter;
        this.titleKey = "auram.map.radar." + key;
        this.accent = accent;
    }
}
