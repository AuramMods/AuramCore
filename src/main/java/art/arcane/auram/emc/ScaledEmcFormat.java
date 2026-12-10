package art.arcane.auram.emc;

import art.arcane.auram.emc.core.EmcFormat;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.text.FieldPosition;
import java.text.NumberFormat;
import java.text.ParsePosition;

/**
 * Replaces ProjectE's EMC formatter. ProjectE stores internal units; this divides by the precision scale and
 * applies Auram's display rules, so every screen, tooltip and Jade line that uses the formatter shows EMC.
 */
public final class ScaledEmcFormat extends NumberFormat {
    private final NumberFormat original;

    public ScaledEmcFormat(NumberFormat original) {
        this.original = original;
    }

    public static BigInteger units(Object number) {
        if (number instanceof BigInteger b) return b;
        if (number instanceof BigDecimal d) return d.toBigInteger();
        if (number instanceof Long || number instanceof Integer || number instanceof Short || number instanceof Byte)
            return BigInteger.valueOf(((Number) number).longValue());
        if (number instanceof Number n) return BigDecimal.valueOf(n.doubleValue()).toBigInteger();
        throw new IllegalArgumentException("Cannot format " + number);
    }

    @Override
    public StringBuffer format(Object number, StringBuffer toAppendTo, FieldPosition pos) {
        return toAppendTo.append(EmcFormat.format(units(number), EmcEconomy.precision()));
    }

    @Override
    public StringBuffer format(double number, StringBuffer toAppendTo, FieldPosition pos) {
        return format((Object) number, toAppendTo, pos);
    }

    @Override
    public StringBuffer format(long number, StringBuffer toAppendTo, FieldPosition pos) {
        return toAppendTo.append(EmcFormat.format(number, EmcEconomy.precision()));
    }

    @Override
    public Number parse(String source, ParsePosition parsePosition) {
        return original.parse(source, parsePosition);
    }

    /** ProjectE's own number style, for mantissas that are already in EMC. */
    public NumberFormat original() {
        return original;
    }
}
