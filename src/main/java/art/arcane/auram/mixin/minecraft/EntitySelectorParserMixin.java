package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.command.IncendiumTypeHint;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.commands.arguments.selector.EntitySelectorParser;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

@Mixin(EntitySelectorParser.class)
abstract class EntitySelectorParserMixin implements IncendiumTypeHint.Parser {
    @Shadow private Predicate<Entity> predicate;
    @Unique private Predicate<Entity> auram$alivePredicate;
    @Unique private int auram$options;
    @Unique private IncendiumTypeHint auram$tag;

    @Inject(method = "parseSelector", at = @At("HEAD"))
    private void auram$startSelector(CallbackInfo ci) {
        auram$alivePredicate = null;
        auram$options = 0;
        auram$tag = null;
    }

    // The vanilla @e branch writes Entity::isAlive here. Later additions change predicate identity.
    @WrapOperation(method = "parseSelector", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
            target = "Lnet/minecraft/commands/arguments/selector/EntitySelectorParser;predicate:Ljava/util/function/Predicate;"))
    private void auram$rememberAlivePredicate(EntitySelectorParser parser, Predicate<Entity> alive, Operation<Void> write) {
        write.call(parser, alive);
        auram$alivePredicate = alive;
    }

    @Inject(method = "parseOptions", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/commands/arguments/selector/options/EntitySelectorOptions$Modifier;handle(Lnet/minecraft/commands/arguments/selector/EntitySelectorParser;)V"))
    private void auram$countOption(CallbackInfo ci) {
        auram$options++;
    }

    @Override
    public void auram$leadingTypeTag(TagKey<EntityType<?>> tag) {
        if (auram$options == 1 && predicate == auram$alivePredicate && predicate != null) {
            auram$tag = IncendiumTypeHint.forTag(tag);
        }
    }

    @Inject(method = "getSelector", at = @At("RETURN"))
    private void auram$copyTypeHint(CallbackInfoReturnable<EntitySelector> result) {
        if (auram$tag != null) ((IncendiumTypeHint.Selector) result.getReturnValue()).auram$typeHint(auram$tag);
    }
}
