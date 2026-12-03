package art.arcane.auram.client.settings;

import java.util.function.BooleanSupplier;

final class SoundEditFlow {
    enum Choice { CANCEL, DISCARD, APPLY }

    private final BooleanSupplier changed;
    private final BooleanSupplier apply;
    private final Runnable discard;
    private Runnable destination;

    SoundEditFlow(BooleanSupplier changed, BooleanSupplier apply, Runnable discard) {
        this.changed = changed;
        this.apply = apply;
        this.discard = discard;
    }

    boolean prompting() { return destination != null; }

    void leave(Runnable next) {
        if (prompting()) return;
        if (changed.getAsBoolean()) destination = next;
        else next.run();
    }

    void resolve(Choice choice) {
        if (!prompting()) return;
        if (choice == Choice.APPLY && !apply.getAsBoolean()) return;
        if (choice == Choice.DISCARD) discard.run();
        var next = destination;
        destination = null;
        if (choice != Choice.CANCEL) next.run();
    }
}
