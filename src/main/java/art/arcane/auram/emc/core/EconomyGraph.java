package art.arcane.auram.emc.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Economy nodes and conversions. Node names are prefixed by kind:
 * {@code i:} item, {@code f:} fluid per mB, {@code c:<kind>:} chemical per mB, {@code e:} energy unit,
 * {@code t<k>:} tag choice, {@code alt:} ingredient alternatives.
 */
public final class EconomyGraph {
    public static final String FE = "e:fe";
    public static final String FURNACE_TICK = "e:furnace_tick";
    public static final String MANA = "e:mana";
    public static final String SOURCE = "e:source";
    public static final String LP = "e:lp";
    public static final String XP = "e:xp";

    private final Map<String, Integer> index = new HashMap<>();
    private final List<String> names = new ArrayList<>();
    private final List<Conversion> conversions = new ArrayList<>();
    private final Map<String, List<String>> choiceMembers = new LinkedHashMap<>();

    public int node(String name) {
        Integer id = index.get(name);
        if (id != null) return id;
        int created = names.size();
        names.add(name);
        index.put(name, created);
        return created;
    }

    public Integer find(String name) {
        return index.get(name);
    }

    public String name(int node) {
        return names.get(node);
    }

    public int size() {
        return names.size();
    }

    public List<String> names() {
        return names;
    }

    public List<Conversion> conversions() {
        return conversions;
    }

    public void add(Conversion conversion) {
        for (Term t : conversion.inputs()) node(t.node());
        for (Term t : conversion.outputs()) node(t.node());
        conversions.add(conversion);
    }

    /** A free choice among members; repeated requests for the same member set share one node. */
    public String choice(String prefix, String label, List<String> members) {
        if (members.size() == 1) return members.get(0);
        String name = prefix + label;
        if (!choiceMembers.containsKey(name)) {
            choiceMembers.put(name, List.copyOf(members));
            node(name);
            for (String member : members) {
                add(new Conversion("choice:" + name + "<" + member, "choice", List.of(new Term(member, 1)),
                        List.of(new Term(name, 1)), Conversion.Kind.CHOICE));
            }
        }
        return name;
    }

    public String alternatives(List<String> members) {
        TreeSet<String> sorted = new TreeSet<>(members);
        if (sorted.size() == 1) return sorted.first();
        return choice("alt:", String.join("|", sorted), List.copyOf(sorted));
    }

    public Map<String, List<String>> choices() {
        return choiceMembers;
    }

    public boolean isChoice(String name) {
        return choiceMembers.containsKey(name);
    }

    public static boolean isItem(String name) {
        return name.startsWith("i:");
    }
}
