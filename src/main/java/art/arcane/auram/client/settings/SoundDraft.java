package art.arcane.auram.client.settings;

import java.util.Objects;

final class SoundDraft<T> {
    private T saved;
    private T value;

    SoundDraft(T saved) {
        this.saved = this.value = saved;
    }

    T value() { return value; }
    T saved() { return saved; }

    boolean changed() { return !Objects.equals(value, saved); }

    void set(T value) { this.value = value; }

    void applied() { saved = value; }

    void discard() { value = saved; }
}
