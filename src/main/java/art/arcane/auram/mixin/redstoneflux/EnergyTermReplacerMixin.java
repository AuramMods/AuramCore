package art.arcane.auram.mixin.redstoneflux;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo
@Mixin(targets = "com.leclowndu93150.redstone_flux.EnergyTermReplacer", remap = false)
public abstract class EnergyTermReplacerMixin {
    @Shadow private static boolean isPrefix(char c) { throw new AssertionError(); }

    /**
     * @author cyberpwn
     * @reason Scan component text in place and only allocate when a term changes.
     */
    @Overwrite
    public static String replaceEnergyTerms(String text) {
        if (text == null) return null;

        int length = text.length();
        StringBuilder result = null;
        int copied = 0;
        for (int i = 0; i + 1 < length; i++) {
            char first = text.charAt(i);
            if (first != 'F' && first != 'f') continue;

            char next = text.charAt(i + 1);
            String replacement;
            int matched;
            if (first == 'F' && next == 'E') {
                if (i + 2 < length && Character.isLetter(text.charAt(i + 2))) continue;
                if (i > 0) {
                    char previous = text.charAt(i - 1);
                    if (Character.isLetter(previous) && !isPrefix(previous)) continue;
                }
                replacement = "RF";
                matched = 2;
            } else if (next == 'o') {
                if (i > 0 && Character.isLetter(text.charAt(i - 1))) continue;
                String term = first == 'F' ? "Forge Energy" : "forge energy";
                if (!text.startsWith(term, i)) continue;
                replacement = first == 'F' ? "Redstone Flux" : "redstone flux";
                matched = term.length();
            } else {
                continue;
            }
            if (result == null) result = new StringBuilder(length);
            result.append(text, copied, i).append(replacement);
            copied = i + matched;
            i = copied - 1;
        }
        return result == null ? text : result.append(text, copied, length).toString();
    }
}
