package art.arcane.auram.mixin.shouldersurfing;

import art.arcane.auram.compat.shouldersurfing.ExpressionPredicates;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.function.Predicate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "com.github.exopandora.shouldersurfing.api.util.Util", remap = false)
public abstract class ExpressionMixin {
    @WrapMethod(method = "expressionToMatchPredicate")
    private static Predicate<String> auram$reusePredicate(String expression, Operation<Predicate<String>> original) {
        return ExpressionPredicates.get(expression, original);
    }
}
