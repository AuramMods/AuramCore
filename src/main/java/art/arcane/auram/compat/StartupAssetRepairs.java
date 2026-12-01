package art.arcane.auram.compat;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.IoSupplier;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public final class StartupAssetRepairs {
    private static final String TERRAMITY_BOOK = "patchouli_books/terramity_guidebook/";
    private static final String CREDITS = "/entries/overview/credits.json";

    private StartupAssetRepairs() {}

    public static IoSupplier<InputStream> wrap(ResourceLocation id, String pack, IoSupplier<InputStream> source) {
        boolean sentry = id.getNamespace().equals("aether") && id.getPath().equals("sounds.json")
                && pack.endsWith(":packs/resource/sounds/sentry");
        boolean credits = id.getNamespace().equals("terramity")
                && (pack.equals("mod_resources") || pack.startsWith("mod:terramity"))
                && (id.getPath().equals(TERRAMITY_BOOK + "es_419" + CREDITS)
                    || id.getPath().equals(TERRAMITY_BOOK + "ru_ru" + CREDITS));
        if (!sentry && !credits) return source;

        return () -> {
            try (var input = source.get()) {
                byte[] original = input.readAllBytes();
                String json = new String(original, StandardCharsets.UTF_8).replace("\r\n", "\n");
                String repaired = sentry ? repairSentry(json) : repairCredits(json, id.getPath().contains("/ru_ru/"));
                return new ByteArrayInputStream(repaired.equals(json) ? original : repaired.getBytes(StandardCharsets.UTF_8));
            }
        };
    }

    static String repairSentry(String json) {
        String strayBrace = "\n  {\n  \"entity.sentry.squish\"";
        if (!json.contains(strayBrace)) return json;
        return json.replace(strayBrace, "\n  \"entity.sentry.squish\"")
                .replace("\n  },\n}", "\n  }\n}");
    }

    public static byte[] repairSentry(ResourceLocation id, byte[] source) {
        if (!id.getNamespace().equals("aether") || !id.getPath().equals("sounds.json")) return source;
        String json = new String(source, StandardCharsets.UTF_8).replace("\r\n", "\n");
        String repaired = repairSentry(json);
        return repaired.equals(json) ? source : repaired.getBytes(StandardCharsets.UTF_8);
    }

    static String repairCredits(String json, boolean russian) {
        if (!russian) return json.replace("    }\n\t{", "    },\n\t{");
        String legacyLink = "\t{\n\t  \"url\": \"https://t.me/death_nick\",";
        if (!json.contains(legacyLink)) return json;
        return json.replace(",\n    }\n" + legacyLink, "\n    },\n" + legacyLink)
                .replace(legacyLink, "\t{\n      \"type\": \"patchouli:link\",\n"
                        + "      \"text\": \"Telegram Kit_1112\",\n\t  \"url\": \"https://t.me/death_nick\",");
    }

    public static ResourceLocation textureAlias(ResourceLocation id) {
        String path = id.getPath();
        if (id.getNamespace().equals("midnight") && path.startsWith("textures/entity/signs/")) {
            if (path.equals("textures/entity/signs/dark_willow.png")) {
                // Midnight 0.6.7 spells the standing sign texture with one l.
                return id.withPath("textures/block_entity/sign/dark_wilow.png");
            }
            return id.withPath("textures/block_entity/sign/" + path.substring("textures/entity/signs/".length()));
        }
        if (id.getNamespace().equals("minecraft") && path.equals("textures/blocks/snow.png")) {
            return id.withPath("textures/block/snow.png");
        }
        return null;
    }
}
