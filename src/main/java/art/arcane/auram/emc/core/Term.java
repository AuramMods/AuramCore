package art.arcane.auram.emc.core;

/** A quantity of one economy node. Amounts are expected values, so chance outputs are fractional. */
public record Term(String node, double amount) {
    public Term scaled(double factor) {
        return new Term(node, amount * factor);
    }
}
