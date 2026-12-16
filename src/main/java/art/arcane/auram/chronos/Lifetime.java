package art.arcane.auram.chronos;

public interface Lifetime {
    java.util.concurrent.atomic.AtomicLong BIRTHS = new java.util.concurrent.atomic.AtomicLong();
    long auram$chronosLifetime();
}
