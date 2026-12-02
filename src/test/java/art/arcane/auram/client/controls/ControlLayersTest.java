package art.arcane.auram.client.controls;

import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ControlLayersTest {
    @Test
    public void layersKeepSourcesAndFallbacksDistinct() {
        var layers = new ControlLayers();
        var base = BindingValue.parse("key.keyboard.a");
        var auram = BindingValue.parse("key.keyboard.keypad.subtract");
        var personal = BindingValue.parse("key.mouse.4:SHIFT");
        layers.register("sample", base);
        assertEquals(new ControlLayers.Resolved(base, ControlLayers.Source.BASE), layers.resolve("sample"));
        layers.replaceAuram(Map.of("sample", auram));
        layers.editPlayer("sample", personal);
        assertEquals(new ControlLayers.Resolved(personal, ControlLayers.Source.PLAYER), layers.resolve("sample"));
        assertTrue(layers.editPlayer("sample", BindingValue.UNBOUND));
        assertEquals(new ControlLayers.Resolved(auram, ControlLayers.Source.AURAM), layers.resolve("sample"));
    }

    @Test
    public void authorUnbindAndMigratedUnbindAreExplicit() {
        var layers = new ControlLayers();
        var key = BindingValue.parse("key.keyboard.a");
        layers.register("sample", key);
        layers.replaceAuram(Map.of("sample", BindingValue.UNBOUND));
        assertEquals(Map.of("sample", BindingValue.UNBOUND), layers.effective());
        layers.replaceAuram(Map.of("sample", key));
        layers.replacePlayer(Map.of("sample", BindingValue.UNBOUND, "absent", key));
        assertEquals(BindingValue.UNBOUND, layers.resolve("sample").value());
        assertEquals(key, layers.player().get("absent"));
    }
}
