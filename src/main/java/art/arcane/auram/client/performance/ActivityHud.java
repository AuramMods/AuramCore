package art.arcane.auram.client.performance;

import art.arcane.auram.Auram;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static art.arcane.auram.client.performance.FrameActivity.*;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class ActivityHud {
    private ActivityHud() {}
    @SubscribeEvent
    public static void render(RenderGuiEvent.Post event) {
        if (!enabled() || Minecraft.getInstance().level == null) return;
        GuiGraphics g = event.getGuiGraphics();
        g.pose().pushPose();
        float fit = Math.min(1f, g.guiHeight() / (float) (48 + 10 * LANES.length));
        g.pose().scale(fit, fit, 1);
        try {
            g.drawManaged(() -> draw(g));
        } finally {
            g.pose().popPose();
        }
    }
    private static void draw(GuiGraphics g) {
        var font = Minecraft.getInstance().font;
        long now = System.nanoTime() / BIN;
        Frame worst = null;
        long scale = 33_333_334;
        for (Frame f : history) {
            if (f == null || f.bin <= now - history.length) continue;
            if (worst == null || f.ns[0] > worst.ns[0]) worst = f;
            for (long value : maxima[Math.floorMod(f.bin, history.length)]) scale = Math.max(scale, value);
        }
        int right = Math.min(g.guiWidth() - 3, 323);
        int left = 109, end = right - 65;
        int rowHeight = Math.max(10, Math.min(12, (g.guiHeight() - 48) / LANES.length));
        int top = 31;
        int bottom = top + rowHeight * LANES.length;
        g.fill(3, 3, right, bottom + 13, 0xde11151b);
        g.drawString(font, "Frame activity   ·   10 s", 8, 7, 0xffffff);
        if (worst == null) return;
        String axis = "log  0–" + Math.round(scale / 1_000_000.0) + " ms";
        g.drawString(font, axis, right - 5 - font.width(axis), 7, 0xb7c0ca);
        String motion = worst.moving ? (worst.turning ? "moving + turning" : "moving") : worst.turning ? "turning" : "still";
        String age = ((now - worst.bin) / 10) + "." + ((now - worst.bin) % 10);
        g.drawString(font, "Peak " + age + " s ago · " + motion + (worst.wet ? " · wet" : " · dry"), 8, 19, 0xc5ccd5);
        // A common logarithmic scale keeps sub-millisecond spikes visible beside a long frame.
        double heightScale = (rowHeight - 1) / Math.log1p(scale / 100_000.0);
        for (int i = 0; i < history.length; i++) {
            long bin = now - (history.length - 1 - i);
            int index = Math.floorMod(bin, history.length);
            Frame f = history[index];
            if (f == null || f.bin != bin) continue;
            int x0 = left + i * (end - left) / history.length;
            int x1 = left + (i + 1) * (end - left) / history.length;
            if (f == worst) g.fill(x0, top, Math.max(x0 + 1, x1), bottom, 0xff62646c);
            for (int row = 0; row < LANES.length; row++) {
                Lane lane = second.order[row];
                long value = maxima[index][lane.ordinal()];
                if (value <= 0) continue;
                int base = top + (row + 1) * rowHeight - 1;
                int h = Math.max(1, (int) Math.round(Math.log1p(value / 100_000.0) * heightScale));
                g.fill(x0, base - h, Math.max(x0 + 1, x1), base, lane.color);
            }
        }
        for (int row = 0; row < LANES.length; row++) {
            Lane lane = second.order[row];
            int y = top + row * rowHeight + 1;
            g.drawString(font, lane.label, 8, y, lane.color);
            long value = second.ns[lane.ordinal()];
            String label = !second.ready() ? "…" : value == 0 && (lane == Lane.LIGHT || lane == Lane.FOG || lane == Lane.RAIN || lane == Lane.FLOOD_GPU)
                    ? "—" : milliseconds(value);
            g.drawString(font, label, right - 5 - font.width(label), y, lane.color);
        }
        g.drawString(font, "−10 s", left, bottom + 1, 0xb7c0ca);
        g.drawString(font, "now", end - font.width("now"), bottom + 1, 0xb7c0ca);
        g.drawString(font, "1s max ms", right - 5 - font.width("1s max ms"), bottom + 1, 0xb7c0ca);
    }
    private static String milliseconds(long ns) {
        if (ns > 0 && ns < 995_000L) {
            long hundredths = Math.round(ns / 10_000.0);
            if (hundredths == 0) return "<0.01";
            return "0." + (hundredths < 10 ? "0" : "") + hundredths;
        }
        long value = Math.round(ns / 100_000.0);
        return value / 10 + "." + value % 10;
    }
}
