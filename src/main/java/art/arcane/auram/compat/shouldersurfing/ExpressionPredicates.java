package art.arcane.auram.compat.shouldersurfing;

import com.google.common.cache.CacheBuilder;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Predicate;

public final class ExpressionPredicates {
    private static volatile ConcurrentMap<String, Predicate<String>> predicates = newCache();

    private static ConcurrentMap<String, Predicate<String>> newCache() {
        return CacheBuilder.newBuilder().maximumSize(256).<String, Predicate<String>>build().asMap();
    }

    public static void reload() {
        predicates = newCache();
    }

    public static Predicate<String> get(String expression, Operation<Predicate<String>> original) {
        if (expression == null) return original.call((Object) null);
        var current = predicates;
        var cached = current.get(expression);
        return cached != null ? cached : current.computeIfAbsent(expression, key -> original.call(key));
    }

    private ExpressionPredicates() {}
}
