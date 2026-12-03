package art.arcane.auram.client.settings;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;

final class SoundVolumeSlider extends AbstractSliderButton {
    private final int max;
    private final boolean showPercent;
    private final IntConsumer change;
    private int volume;

    SoundVolumeSlider(int volume, int max, boolean showPercent, IntConsumer change) {
        super(0, 0, 50, 20, Component.empty(), Math.max(0, Math.min(1, volume / (double) max)));
        this.volume = volume;
        this.max = max;
        this.showPercent = showPercent;
        this.change = change;
        updateMessage();
    }

    @Override
    protected void updateMessage() {
        setMessage(volume == 0 ? Component.translatable("options.off")
                : Component.literal(showPercent ? volume + "%" : Integer.toString(volume)));
    }

    @Override
    protected void applyValue() {
        volume = (int) Math.round(value * max);
        change.accept(volume);
    }
}
