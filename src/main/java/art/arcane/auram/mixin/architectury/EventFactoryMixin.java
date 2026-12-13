package art.arcane.auram.mixin.architectury;

import art.arcane.auram.compat.architectury.EventMethodAdapters;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;

@Pseudo
@Mixin(targets = "dev.architectury.event.EventFactory", remap = false)
abstract class EventFactoryMixin {
    // Mixin merges this initializer into EventFactory, preserving the original lookup class.
    @Unique private static final EventMethodAdapters auram$events = new EventMethodAdapters(MethodHandles.lookup());

    /**
     * @author cyberpwn
     * @reason Reuse the unbound invocation adapter across listener deliveries.
     */
    @Overwrite
    private static Object invokeMethod(Object listener, Method method, Object[] args) throws Throwable {
        return auram$events.invoke(listener, method, args);
    }
}
