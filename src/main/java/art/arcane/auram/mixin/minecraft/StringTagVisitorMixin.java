package art.arcane.auram.mixin.minecraft;

import com.mojang.brigadier.StringReader;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.StringTagVisitor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

@Mixin(StringTagVisitor.class)
abstract class StringTagVisitorMixin {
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
