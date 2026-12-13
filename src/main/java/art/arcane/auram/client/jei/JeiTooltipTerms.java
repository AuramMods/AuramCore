package art.arcane.auram.client.jei;

import art.arcane.auram.mixin.jei.JeiTranslatorAccessor;
import mezz.jei.common.util.StringUtil;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Index static tooltip lines once. Renderers can still add, remove, reorder or rewrite them for a player. */
public final class JeiTooltipTerms {
    private static final Map<String, String[]> lines = new HashMap<>();
    private static Language language;
    private static Locale locale;

    private JeiTooltipTerms() {}

    private static void selectLanguage() {
        var current = Language.getInstance();
        var selected = JeiTranslatorAccessor.auram$localeSupplier().get();
        if (current != language || !selected.equals(locale)) {
            lines.clear();
            language = current;
            locale = selected;
        }
    }

    public static void prepare(Collection<String> rawLines) {
        selectLanguage();
        for (String line : rawLines) words(line);
    }

    public static Set<String> extract(Collection<FormattedText> components) {
        selectLanguage();
        Set<String> terms = new HashSet<>();
        for (var component : components) terms.addAll(Arrays.asList(words(component.getString())));
        return terms;
    }

    private static String[] words(String line) {
        String[] known = lines.get(line);
        if (known != null) return known;
        String[] result = StringUtil.removeChatFormatting(line).toLowerCase(locale).split(" ");
        if (lines.size() < 200_000) lines.put(line, result);
        return result;
    }
}
