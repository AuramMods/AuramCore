package art.arcane.auram.emc.core;

import java.math.BigInteger;

/**
 * Display rules for scaled EMC. Values of at least one EMC show whole numbers with grouping. Smaller
 * values show two significant digits and at most three decimals: {@code 0.xy}, {@code 0.0xy}, {@code 0.00x}.
 * Digits are truncated, never rounded up, so a displayed value is never more than the real one.
 */
public final class EmcFormat {
    private EmcFormat() {
    }

    public static String format(BigInteger units, long precision) {
        if (units.signum() < 0) return "-" + format(units.negate(), precision);
        BigInteger s = BigInteger.valueOf(precision);
        BigInteger[] whole = units.divideAndRemainder(s);
        if (whole[0].signum() > 0) return group(whole[0].toString());
        long frac = whole[1].longValue();
        if (frac == 0) return "0";
        // three decimals in thousandths, independent of the precision scale
        long thousandths = BigInteger.valueOf(frac).multiply(BigInteger.valueOf(1000)).divide(s).longValue();
        if (thousandths == 0) return "0";
        if (thousandths >= 100) return String.format("0.%02d", thousandths / 10);
        if (thousandths >= 10) return String.format("0.0%02d", thousandths);
        return "0.00" + thousandths;
    }

    public static String format(long units, long precision) {
        return format(BigInteger.valueOf(units), precision);
    }

    /** Exact decimal for reports: every unit shown. */
    public static String plain(long units, long precision) {
        return new java.math.BigDecimal(units).divide(new java.math.BigDecimal(precision)).stripTrailingZeros().toPlainString();
    }

    private static String group(String digits) {
        StringBuilder out = new StringBuilder();
        int lead = digits.length() % 3;
        if (lead == 0) lead = 3;
        out.append(digits, 0, lead);
        for (int i = lead; i < digits.length(); i += 3) out.append(',').append(digits, i, i + 3);
        return out.toString();
    }
}
