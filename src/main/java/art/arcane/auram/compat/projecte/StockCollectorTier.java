package art.arcane.auram.compat.projecte;

/** Stock ProjectE amounts of a collector tier, before the economy tie scales them. */
public interface StockCollectorTier {
    long auram$stockGen();

    double auram$tierMultiplier();
}
