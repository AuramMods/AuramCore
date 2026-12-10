package art.arcane.auram.emc.core;

import java.util.List;

/**
 * One way the pack turns inputs into outputs. Energy is modeled as input terms on energy nodes,
 * so every cost is a node value times an amount.
 *
 * @param id       recipe id or a synthetic id for implicit conversions
 * @param type     recipe type or implicit source (fuel, bucket, transmutation, loot, tag)
 * @param inputs   consumed inputs, including energy
 * @param outputs  expected outputs; chance outputs carry fractional amounts
 * @param kind     how the conversion is treated by pricing and the audit
 */
public record Conversion(String id, String type, List<Term> inputs, List<Term> outputs, Kind kind) {
    public enum Kind {
        /** A normal recipe: prices its outputs and is checked by the audit. */
        RECIPE,
        /** Choice edge (tag member or ingredient alternative): free, one-way. */
        CHOICE,
        /** Energy derivation (coal to FE, furnace ticks, mana...): defines the energy convention. */
        ENERGY,
        /** Block break drops with the best tool. */
        DROP,
        /**
         * Gathering that cannot be bought (one mob kill, one opened chest). Each output is bounded on its own by
         * the source's value; no arbitrage check applies because a condenser cannot produce the input.
         */
        LOOT
    }

    public boolean isChoice() {
        return kind == Kind.CHOICE;
    }
}
