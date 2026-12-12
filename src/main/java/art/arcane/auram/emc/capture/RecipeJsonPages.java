package art.arcane.auram.emc.capture;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonWriter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Appends compact UTF-8 recipe records. Published byte ranges are never overwritten. */
final class RecipeJsonPages {
    private static final int PAGE_SIZE = 64 * 1024;
    private static final TypeAdapter<JsonElement> JSON = new Gson().getAdapter(JsonElement.class);
    private Page page;

    interface Entry {
        JsonObject read();
    }

    private record Slice(byte[] bytes, int offset, int length) implements Entry {
        public JsonObject read() {
            return JsonParser.parseString(new String(bytes, offset, length, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static final class Page extends ByteArrayOutputStream {
        final OutputStreamWriter utf8 = new OutputStreamWriter(this, StandardCharsets.UTF_8.newEncoder());

        Page() { super(PAGE_SIZE); }

        Slice slice(int start) {
            // A record that outgrew the page must not retain a second copy of earlier records.
            if (count > PAGE_SIZE) return new Slice(Arrays.copyOfRange(buf, start, count), 0, count - start);
            return new Slice(buf, start, count - start);
        }
    }

    Entry append(JsonObject recipe) {
        if (page == null) page = new Page();
        int start = page.size();
        try {
            // A fresh JSON document shares the page's UTF-8 encoder with preceding records.
            var writer = new JsonWriter(page.utf8) {
                @Override
                public JsonWriter value(Number number) throws IOException {
                    // Gson 2.10's reader treats numeric tokens filling its 1024-char buffer as strings.
                    if (number != null && number.toString().length() >= 1024) {
                        throw new IllegalArgumentException("Number exceeds Gson reader token limit");
                    }
                    return super.value(number);
                }
            };
            JSON.write(writer, recipe);
            writer.flush();
            var slice = page.slice(start);
            if (page.size() >= PAGE_SIZE) page = null;
            return slice;
        } catch (CharacterCodingException | IllegalArgumentException unrepresentable) {
            // A script can supply non-finite numbers or unpaired surrogates. Keep those trees lossless.
            page = null;
            JsonObject frozen = recipe.deepCopy();
            return frozen::deepCopy;
        } catch (IOException impossible) {
            throw new UncheckedIOException(impossible);
        }
    }
}
