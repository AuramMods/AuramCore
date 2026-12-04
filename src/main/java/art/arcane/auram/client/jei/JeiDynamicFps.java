package art.arcane.auram.client.jei;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.ModList;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

final class JeiDynamicFps {
    private static MethodHandle powerState = findPowerState();

    private JeiDynamicFps() {}

    static boolean isIdle() {
        if (powerState == null) return false;
        try {
            Enum<?> state = (Enum<?>) powerState.invokeExact();
            return state != null && state.name().equals("ABANDONED");
        } catch (Throwable failure) {
            if (failure instanceof Error error && !(error instanceof LinkageError)) throw error;
            powerState = null;
            LogUtils.getLogger().debug("Could not read Dynamic FPS idle state for JEI", failure);
            return false;
        }
    }

    private static MethodHandle findPowerState() {
        if (!ModList.get().isLoaded("dynamic_fps")) return null;
        try {
            return MethodHandles.publicLookup().unreflect(Class.forName("dynamic_fps.impl.DynamicFPSMod")
                    .getMethod("powerState")).asType(MethodType.methodType(Enum.class));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            LogUtils.getLogger().debug("Dynamic FPS idle state is unavailable for JEI", failure);
            return null;
        }
    }
}
