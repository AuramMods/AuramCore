package art.arcane.auram.client.settings;

import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

final class GeneralSoundSettings {
    private final Options options;
    private final List<Edit<?>> edits = new ArrayList<>();
    private final List<SettingsList.Row> rows = new ArrayList<>();

    GeneralSoundSettings(Minecraft client) {
        options = client.options;
        for (var source : SoundSource.values()) {
            add(options.getSoundSourceOptionInstance(source), draft -> new SoundVolumeSlider(
                    percent(draft.value()), 100, false,
                    volume -> draft.set(volume == percent(draft.saved()) ? draft.saved() : volume / 100.0)));
        }
        add(options.soundDevice(), draft -> {
            var available = client.getSoundManager().getAvailableSoundDevices();
            var devices = Stream.concat(Stream.concat(Stream.of(""), available.stream()), Stream.of(draft.value()))
                    .distinct().toList();
            return CycleButton.builder(GeneralSoundSettings::deviceLabel).withValues(devices)
                    .withInitialValue(draft.value()).displayOnlyValue()
                    .create(0, 0, 40, 20, Component.translatable("options.audioDevice"),
                            (button, device) -> draft.set(device));
        });
        add(options.showSubtitles(), draft -> CycleButton.onOffBuilder(draft.value()).displayOnlyValue()
                .create(0, 0, 40, 20, Component.translatable("options.showSubtitles"),
                        (button, enabled) -> draft.set(enabled)));
        add(options.directionalAudio(), draft -> CycleButton.onOffBuilder(draft.value()).displayOnlyValue()
                .withTooltip(enabled -> Tooltip.create(Component.translatable(
                        enabled ? "options.directionalAudio.on.tooltip" : "options.directionalAudio.off.tooltip")))
                .create(0, 0, 40, 20, Component.translatable("options.directionalAudio"),
                        (button, enabled) -> draft.set(enabled)));
    }

    private <T> void add(OptionInstance<T> option, Function<SoundDraft<T>, AbstractWidget> control) {
        var draft = new SoundDraft<>(option.get());
        edits.add(new Edit<>(option, draft));
        var label = Component.literal(option.toString());
        rows.add(new SettingsList.Row(label, label.getString(), () -> List.of(control.apply(draft)), List::of));
    }

    private static Component deviceLabel(String device) {
        String prefix = "OpenAL Soft on ";
        if (device.isEmpty()) return Component.translatable("options.audioDevice.default");
        return Component.literal(device.startsWith(prefix) ? device.substring(prefix.length()) : device);
    }

    private static int percent(double value) { return (int) Math.round(value * 100); }

    List<SettingsList.Row> rows() { return rows; }

    boolean changed() { return edits.stream().anyMatch(edit -> edit.draft().changed()); }

    void apply() {
        edits.forEach(Edit::write);
        options.save();
        edits.forEach(Edit::markSaved);
    }

    private record Edit<T>(OptionInstance<T> option, SoundDraft<T> draft) {
        void write() {
            if (draft.changed()) option.set(draft.value());
        }

        void markSaved() {
            draft.set(option.get());
            draft.applied();
        }
    }
}
