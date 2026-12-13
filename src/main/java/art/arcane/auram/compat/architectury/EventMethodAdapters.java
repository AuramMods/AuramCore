package art.arcane.auram.compat.architectury;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;

public final class EventMethodAdapters {
    private static final MethodType DISPATCH = MethodType.methodType(Object.class, Object.class, Object[].class);
    private final MethodHandles.Lookup lookup;
    private final ClassValue<ConcurrentHashMap<Method, MethodHandle>> adapters = new ClassValue<>() {
        @Override protected ConcurrentHashMap<Method, MethodHandle> computeValue(Class<?> owner) {
            return new ConcurrentHashMap<>();
        }
    };

    public EventMethodAdapters(MethodHandles.Lookup lookup) {
        this.lookup = lookup;
    }

    @SuppressWarnings("deprecation")
    public Object invoke(Object listener, Method method, Object[] args) throws Throwable {
        // An accessibility override belongs to this Method object, not to all equal Methods.
        if (method.isAccessible()) return lookup.unreflect(method).bindTo(listener).invokeWithArguments(args);
        var methods = adapters.get(method.getDeclaringClass());
        MethodHandle adapter = methods.get(method);
        if (adapter == null) {
            synchronized (methods) {
                adapter = methods.get(method);
                if (adapter == null) {
                    // Proxy arguments already contain the final array for a varargs call.
                    // A zero-length spread accepts null proxy args; asType boxes returns, including void -> null.
                    adapter = lookup.unreflect(method).asFixedArity()
                            .asSpreader(Object[].class, method.getParameterCount()).asType(DISPATCH);
                    methods.put(method, adapter);
                }
            }
        }
        return (Object) adapter.invokeExact(listener, args);
    }
}
