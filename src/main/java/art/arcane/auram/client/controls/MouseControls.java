package art.arcane.auram.client.controls;

import art.arcane.auram.client.settings.SettingsList;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

final class MouseControls {
    private MouseControls() {}

    static List<SettingsList.Row> rows(Minecraft client) {
        var options = client.options;
        var values = new ArrayList<>(List.of(options.sensitivity(), options.invertYMouse(), options.mouseWheelSensitivity(),
                options.discreteMouseScroll(), options.touchscreen()));
        if (InputConstants.isRawMouseInputSupported()) values.add(options.rawMouseInput());
        return values.stream().map(option -> SettingsList.nativeOption(client, option)).toList();
    }
}
