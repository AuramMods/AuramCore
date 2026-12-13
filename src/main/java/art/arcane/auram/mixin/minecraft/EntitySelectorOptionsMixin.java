package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.command.IncendiumTypeHint;
import net.minecraft.commands.arguments.selector.EntitySelectorParser;
import net.minecraft.commands.arguments.selector.options.EntitySelectorOptions;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(EntitySelectorOptions.class)
abstract class EntitySelectorOptionsMixin {
    @Inject(method = {"lambda$bootStrap$44", "m_121533_"}, remap = false,
            at = @At(value = "INVOKE", ordinal = 0, remap = true, target =
            "Lnet/minecraft/commands/arguments/selector/EntitySelectorParser;addPredicate(Ljava/util/function/Predicate;)V"),
            locals = LocalCapture.CAPTURE_FAILHARD)
    private static void auram$recordPositiveTypeTag(EntitySelectorParser parser, CallbackInfo ci,
                                                    int cursor, boolean inverted, TagKey<EntityType<?>> tag) {
        if (!inverted) ((IncendiumTypeHint.Parser) parser).auram$leadingTypeTag(tag);
    }
}
