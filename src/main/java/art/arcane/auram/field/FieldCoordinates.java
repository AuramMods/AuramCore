package art.arcane.auram.field;

import art.arcane.auram.Auram;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.InterModProcessEvent;

@Mod.EventBusSubscriber(modid = Auram.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class FieldCoordinates {
    private static volatile Function<Level, UnaryOperator<Vec3>> frames = level -> null;

    private FieldCoordinates() {}

    @SubscribeEvent
    @SuppressWarnings("unchecked")
    public static void connect(InterModProcessEvent event) {
        event.getIMCStream("cubism_field_position_v1"::equals)
                .filter(message -> "cubism".equals(message.senderModId()))
                .forEach(message -> frames = (Function<Level, UnaryOperator<Vec3>>) message.messageSupplier().get());
    }

    public static UnaryOperator<Vec3> frame(Level level) {
        return frames.apply(level);
    }
}
