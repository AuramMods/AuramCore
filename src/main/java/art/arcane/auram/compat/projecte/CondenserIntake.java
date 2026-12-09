package art.arcane.auram.compat.projecte;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;

public final class CondenserIntake {
    private BigDecimal carry = BigDecimal.ZERO;

    public record Credit(long net, BigDecimal remainder) {}

    /** Returns the largest gross transfer whose rounded credit fits in the remaining storage. */
    public long acceptedGross(long offered, long room, BigDecimal yield) {
        if (offered <= 0 || room <= 0) return 0;
        if (creditAmount(BigInteger.valueOf(offered), yield).toBigInteger().compareTo(BigInteger.valueOf(room)) <= 0) {
            return offered;
        }
        return BigDecimal.valueOf(room).add(BigDecimal.ONE).subtract(carry)
                .divide(yield, 0, RoundingMode.CEILING).longValueExact() - 1;
    }

    public Credit quote(BigInteger gross, long room, BigDecimal yield) {
        if (room <= 0) return null;
        BigDecimal exact = creditAmount(gross, yield);
        BigInteger net = exact.toBigInteger();
        return net.compareTo(BigInteger.valueOf(room)) <= 0
                ? new Credit(net.longValueExact(), exact.subtract(new BigDecimal(net)))
                : null;
    }

    private BigDecimal creditAmount(BigInteger gross, BigDecimal yield) {
        return new BigDecimal(gross).multiply(yield).add(carry);
    }

    public void commit(Credit credit) {
        carry = credit.remainder();
    }

    public BigDecimal carry() {
        return carry;
    }

    public void restore(BigDecimal carry) {
        this.carry = carry.signum() >= 0 && carry.compareTo(BigDecimal.ONE) < 0 ? carry : BigDecimal.ZERO;
    }
}
