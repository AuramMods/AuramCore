package art.arcane.auram.client.jei;

import mezz.jei.core.search.LimitedStringStorage;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Ordered typed ingredient IDs and the postings for each JEI search prefix. */
final class JeiSearchDocuments {
    private static final int MAGIC = 0x4a534431;
    private static final int MAX_ROWS = 500_000;
    record Id(String type, String uid) {}
    final Map<Id, Map<Character, Set<String>>> rows;
    final Map<Character, LimitedStringStorage<Id>> fields = new HashMap<>();

    JeiSearchDocuments(Map<Id, Map<Character, Set<String>>> rows) {
        this.rows = rows;
        rows.forEach((id, doc) -> doc.forEach((prefix, terms) -> {
            var index = fields.computeIfAbsent(prefix, ignored -> new LimitedStringStorage<>());
            for (String term : terms) index.put(term, id);
        }));
    }

    static void write(DataOutput out, String context, Map<Id, Map<Character, Set<String>>> rows) throws IOException {
        out.writeInt(MAGIC);
        out.writeUTF(context);
        out.writeInt(rows.size());
        Map<Character, Map<String, List<Integer>>> postings = new LinkedHashMap<>();
        int ordinal = 0;
        for (var row : rows.entrySet()) {
            out.writeUTF(row.getKey().type);
            out.writeUTF(row.getKey().uid);
            for (var field : row.getValue().entrySet()) {
                var terms = postings.computeIfAbsent(field.getKey(), ignored -> new LinkedHashMap<>());
                for (String term : field.getValue()) terms.computeIfAbsent(term, ignored -> new ArrayList<>()).add(ordinal);
            }
            ordinal++;
        }
        out.writeInt(postings.size());
        for (var field : postings.entrySet()) {
            out.writeChar(field.getKey());
            out.writeInt(field.getValue().size());
            for (var term : field.getValue().entrySet()) {
                out.writeUTF(term.getKey());
                out.writeInt(term.getValue().size());
                for (int row : term.getValue()) out.writeInt(row);
            }
        }
    }

    static Map<Id, Map<Character, Set<String>>> read(DataInput in, String context) throws IOException {
        if (in.readInt() != MAGIC || !in.readUTF().equals(context)) throw new IOException("JEI search inputs changed");
        int count = bounded(in.readInt(), MAX_ROWS);
        List<Map<Character, Set<String>>> byOrdinal = new ArrayList<>(count);
        Map<Id, Map<Character, Set<String>>> rows = new LinkedHashMap<>();
        for (int i = 0; i < count; i++) {
            Map<Character, Set<String>> doc = new HashMap<>();
            rows.put(new Id(in.readUTF(), in.readUTF()), doc);
            byOrdinal.add(doc);
        }
        int fields = bounded(in.readInt(), 64);
        for (int i = 0; i < fields; i++) {
            char prefix = in.readChar();
            int terms = bounded(in.readInt(), 4_000_000);
            for (int j = 0; j < terms; j++) {
                String term = in.readUTF();
                int size = bounded(in.readInt(), count);
                for (int k = 0; k < size; k++) {
                    byOrdinal.get(bounded(in.readInt(), count - 1)).computeIfAbsent(prefix,
                            ignored -> new LinkedHashSet<>()).add(term);
                }
            }
        }
        return rows;
    }

    private static int bounded(int value, int max) throws IOException {
        if (value < 0 || value > max) throw new IOException("Invalid JEI catalog length or row " + value);
        return value;
    }
}
