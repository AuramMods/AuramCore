package art.arcane.auram.mixin.minecraft;

import com.mojang.brigadier.StringReader;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.EndTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.ShortTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.StringTagVisitor;
import net.minecraft.nbt.Tag;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Set;

@Mixin(StringTagVisitor.class)
abstract class StringTagVisitorMixin {
    @Shadow @Final private StringBuilder builder;
    @Unique private int auram$childStart;
    @Unique private static final Set<Class<?>> auram$vanillaTags = Set.of(
            EndTag.class, ByteTag.class, ShortTag.class, IntTag.class, LongTag.class, FloatTag.class,
            DoubleTag.class, ByteArrayTag.class, StringTag.class, ListTag.class, CompoundTag.class,
            IntArrayTag.class, LongArrayTag.class);

    @Redirect(method = {"visitCompound", "visitList"}, at = @At(value = "NEW", target = "()Lnet/minecraft/nbt/StringTagVisitor;"))
    private StringTagVisitor auram$reuseVisitor() {
        return (StringTagVisitor) (Object) this;
    }

    @Redirect(method = {"visitCompound", "visitList"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/nbt/StringTagVisitor;visit(Lnet/minecraft/nbt/Tag;)Ljava/lang/String;"))
    private String auram$appendChild(StringTagVisitor visitor, Tag child) {
        if (visitor.getClass() != StringTagVisitor.class || child == null || !auram$vanillaTags.contains(child.getClass())) {
            return new StringTagVisitor().visit(child);
        }
        int parentStart = auram$childStart;
        int childStart = builder.length();
        auram$childStart = childStart;
        try {
            child.accept(visitor);
            return ""; // The parent's append has nothing left to copy.
        } catch (RuntimeException | Error failure) {
            builder.setLength(childStart);
            throw failure;
        } finally {
            auram$childStart = parentStart;
        }
    }

    @ModifyExpressionValue(method = "visitCompound", at = @At(value = "INVOKE", target = "Ljava/lang/StringBuilder;length()I"))
    private int auram$compoundLength(int length) {
        return length - auram$childStart;
    }

    /**
     * @author Auram
     * @reason Brigadier's unquoted characters match the SNBT key pattern without allocating a matcher.
     */
    @Overwrite
    protected static String handleEscape(String key) {
        for (int i = 0; i < key.length(); i++) {
            if (!StringReader.isAllowedInUnquotedString(key.charAt(i))) return StringTag.quoteAndEscape(key);
        }
        return key.isEmpty() ? StringTag.quoteAndEscape(key) : key;
    }
}
