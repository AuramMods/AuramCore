package art.arcane.auram.compat.softimprints;

import java.lang.reflect.Method;

/** Caches the public converter or a null entry when this enum uses its name. */
public final class FromIdMethods extends ClassValue<Method> {
    @Override
    protected Method computeValue(Class<?> type) {
        try {
            return type.getMethod("fromId", String.class);
        } catch (NoSuchMethodException absent) {
            return null;
        }
    }
}
