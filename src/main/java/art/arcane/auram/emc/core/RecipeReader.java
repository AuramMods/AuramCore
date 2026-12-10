package art.arcane.auram.emc.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Turns live recipes into conversions. Recipe JSON is the primary source because every mod's
 * serializer describes inputs, outputs, chances and energy there. Keys get a role from their name
 * (with per-serializer overrides in {@link RecipeSchemas}); recipes built in code fall back to
 * {@code getIngredients()/getResultItem()}.
 */
public final class RecipeReader {
    enum Role { INPUT, INPUT_LIST, OUTPUT, CATALYST, IGNORE }

    enum Ctx { ITEM, FLUID, CHEMICAL }

    private static final Map<String, Role> DEFAULT_ROLES = new HashMap<>();
    private static final Set<String> FURNACE_TYPES = Set.of("minecraft:smelting", "minecraft:blasting", "minecraft:smoking");

    static {
        for (String k : List.of("ingredient", "input", "itemInput", "item_input", "extraInput", "fluid", "fluid_input",
                "fluidInput", "chemicalInput", "gasInput", "infusionInput", "slurryInput", "pigmentInput", "base", "addition",
                "template", "reagent", "mercury", "salt", "sulfur", "solvent", "mix", "input_fluid", "inputFluid",
                "fluidIngredient", "container", "mainInput", "leftInput", "rightInput", "secondaryInput", "inputItem",
                "input_item", "fluid_ingredient", "middle", "top", "bottom", "core", "inputGas", "input_gas",
                "itemIngredient", "inputFluids", "catalystFluid"))
            DEFAULT_ROLES.put(k, Role.INPUT);
        for (String k : List.of("ingredients", "inputs", "inputItems", "pedestalItems", "extra_items", "sources",
                "fluid_inputs", "fluidInputs", "item_inputs", "itemInputs", "additives", "fluids", "input_items",
                "ingredientList", "pedestals", "inputs_items"))
            DEFAULT_ROLES.put(k, Role.INPUT_LIST);
        for (String k : List.of("result", "results", "output", "outputs", "mainOutput", "outputItem", "outputFluid",
                "output_fluid", "fluid_output", "fluidResult", "byproducts", "leftGasOutput", "rightGasOutput", "gasOutput",
                "chemicalOutput", "itemOutput", "secondaryOutput", "bonus", "fluidOutput", "outputs_items", "output_item",
                "fluid_result", "item_output", "outputGas", "slurryOutput", "infuseOutput", "pigmentOutput", "result_fluid",
                "resultFluid", "secondary"))
            DEFAULT_ROLES.put(k, Role.OUTPUT);
        for (String k : List.of("cast", "catalyst", "tool", "tools", "soil", "mold", "catalysts", "pattern_item", "target"))
            DEFAULT_ROLES.put(k, Role.CATALYST);
    }

    private final EconomyGraph graph;
    private final RegistryIndex registry;
    private final RecipeSchemas schemas;
    public final Map<String, TypeStats> stats = new TreeMap<>();

    /** Machine time: ticks for recipes that state none, and the recipe types done by hand (no time charged). */
    private double defaultMachineTicks = 0;
    private java.util.function.Predicate<String> manualType = t -> true;
    private static final List<String> TIME_KEYS = List.of("processingTime", "processing_time", "processTime", "process_time",
            "duration", "time", "ticks", "craftingTime", "crafting_time", "cookTime", "cook_time", "recipeTime", "work", "smeltTime");

    /** Charges machine recipes without an energy input their processing time in furnace burn ticks (time and power). */
    public void machineTime(double defaultTicks, java.util.function.Predicate<String> manual) {
        this.defaultMachineTicks = defaultTicks;
        this.manualType = manual;
    }

    public RecipeReader(EconomyGraph graph, RegistryIndex registry, RecipeSchemas schemas) {
        this.graph = graph;
        this.registry = registry;
        this.schemas = schemas;
    }

    public static final class TypeStats {
        public int recipes, json, generic, skipped;
        public final Map<String, Integer> reasons = new TreeMap<>();
        public final Map<String, Integer> unknownKeys = new TreeMap<>();

        void reason(String reason) {
            skipped++;
            reasons.merge(reason, 1, Integer::sum);
        }
    }

    /** Thrown inside a recipe when it cannot become a safe conversion. */
    static final class Skip extends RuntimeException {
        Skip(String reason) {
            super(reason, null, false, false);
        }
    }

    public void read(RecipeRecord record) {
        String type = record.json() != null && record.json().has("type")
                ? record.json().get("type").getAsString() : String.valueOf(record.serializer());
        TypeStats s = stats.computeIfAbsent(type, k -> new TypeStats());
        s.recipes++;
        if (record.special() && record.json() == null) {
            s.reason("special");
            return;
        }
        RecipeSchemas.Schema schema = schemas.get(type);
        if (schema.skip()) {
            s.reason("schema skip");
            return;
        }
        String jsonFailure = null;
        if (record.json() != null) {
            try {
                Conversion conversion = fromJson(record, type, schema, s);
                graph.add(conversion);
                s.json++;
                return;
            } catch (Skip skip) {
                jsonFailure = skip.getMessage();
            } catch (RuntimeException e) {
                jsonFailure = "json error " + e.getClass().getSimpleName();
            }
        }
        if (!record.special() && record.genericResult() != null && !record.genericInputs().isEmpty()
                && !record.genericResultNbt()) {
            Conversion generic = fromGeneric(record, type, schema);
            if (generic != null) {
                graph.add(generic);
                s.generic++;
                return;
            }
        }
        s.reason(jsonFailure != null ? jsonFailure : record.json() == null ? "no json, no generic data" : "no conversion");
    }

    private Conversion fromGeneric(RecipeRecord record, String type, RecipeSchemas.Schema schema) {
        List<Term> inputs = new ArrayList<>();
        for (List<String> options : record.genericInputs()) {
            if (options.isEmpty()) continue;
            Map<String, Double> counted = new TreeMap<>();
            for (String option : options) {
                int star = option.indexOf('*');
                String id = star < 0 ? option : option.substring(0, star);
                double count = star < 0 ? 1 : Double.parseDouble(option.substring(star + 1));
                counted.merge("i:" + id, count, Math::min);
            }
            double amount = counted.values().iterator().next();
            inputs.add(new Term(graph.alternatives(List.copyOf(counted.keySet())), amount));
        }
        if (inputs.isEmpty()) return null;
        List<Term> outputs = new ArrayList<>();
        outputs.add(new Term("i:" + record.genericResult(), record.genericCount()));
        if (isCrafting(record, type)) addRemainders(record.genericInputs(), outputs);
        addEnergy(schema, null, type, record.recipeType(), inputs);
        return new Conversion(record.id(), type, merge(inputs), merge(outputs), Conversion.Kind.RECIPE);
    }

    private static boolean isCrafting(RecipeRecord record, String type) {
        return "minecraft:crafting".equals(record.recipeType()) || type.startsWith("minecraft:crafting");
    }

    private void addRemainders(List<List<String>> inputs, List<Term> outputs) {
        for (List<String> options : inputs) {
            if (options.size() != 1) continue;
            String id = options.get(0);
            String remainder = registry.remainders.get(id);
            if (remainder != null && !remainder.equals(id)) outputs.add(new Term("i:" + remainder, 1));
        }
    }

    Conversion fromJson(RecipeRecord record, String type, RecipeSchemas.Schema schema, TypeStats stats) {
        JsonObject json = record.json();
        List<Term> inputs = new ArrayList<>();
        List<Term> outputs = new ArrayList<>();
        List<String> singleInputs = new ArrayList<>();
        // A summoning ritual makes a mob; its result is only a display item. What the player gets is the mob's drops,
        // so the ritual prices one kill of that mob and the kill's loot does the rest.
        String summon = type.equals("occultism:ritual") && json.has("entity_to_summon") && json.get("entity_to_summon").isJsonPrimitive()
                ? json.get("entity_to_summon").getAsString() : null;
        if (type.equals("create:sequenced_assembly")) {
            sequenced(json, inputs, outputs);
        } else {
            if (json.has("pattern") && json.has("key") && json.get("key").isJsonObject() && json.get("pattern").isJsonArray()) {
                shaped(json, inputs, singleInputs);
            }
            for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
                String key = entry.getKey();
                if (key.equals("key") || key.equals("pattern") || summon != null && key.equals("result")) continue;
                Role role = schema.role(key);
                if (role == null) role = DEFAULT_ROLES.get(key);
                if (role == null) {
                    if (looksLikeStack(entry.getValue())) stats.unknownKeys.merge(key, 1, Integer::sum);
                    continue;
                }
                JsonElement value = entry.getValue();
                switch (role) {
                    case INPUT -> {
                        if (key.equals("container") && !type.startsWith("farmersdelight:")) break;
                        Term t = input(value, ctxFor(key), key);
                        if (t == null) throw new Skip("unresolved input " + key);
                        double amount = sibling(json, key, t.amount());
                        inputs.add(new Term(t.node(), amount));
                        if (isPlainItem(value)) singleInputs.add(t.node());
                    }
                    case INPUT_LIST -> {
                        if (!value.isJsonArray()) {
                            Term t = input(value, ctxFor(key), key);
                            if (t == null) throw new Skip("unresolved input " + key);
                            inputs.add(t);
                            break;
                        }
                        for (JsonElement e : value.getAsJsonArray()) {
                            if (e == null || e.isJsonNull()) continue;
                            Term t = input(e, ctxFor(key), key);
                            if (t == null) throw new Skip("unresolved input " + key);
                            inputs.add(t);
                            if (isPlainItem(e)) singleInputs.add(t.node());
                        }
                    }
                    case OUTPUT -> outputs(json, key, value, ctxFor(key), outputs);
                    case CATALYST -> {
                        if (key.equals("cast") && json.has("cast_consumed") && json.get("cast_consumed").getAsBoolean()) {
                            Term t = input(value, Ctx.ITEM, key);
                            if (t == null) throw new Skip("unresolved cast");
                            inputs.add(t);
                        }
                    }
                    case IGNORE -> {
                    }
                }
            }
        }
        if (summon != null) outputs.add(new Term("m:" + summon, 1));
        if (inputs.isEmpty()) throw new Skip("no inputs");
        if (outputs.isEmpty()) throw new Skip("no outputs");
        double resultCount = resultCount(json, type);
        if (resultCount != 1) {
            for (int i = 0; i < outputs.size(); i++) outputs.set(i, outputs.get(i).scaled(resultCount));
        }
        if (isCrafting(record, type)) {
            for (String node : singleInputs) {
                String remainder = registry.remainders.get(node.substring(2));
                if (node.startsWith("i:") && remainder != null && !("i:" + remainder).equals(node)) outputs.add(new Term("i:" + remainder, 1));
            }
        }
        if (FURNACE_TYPES.contains(type) && json.has("experience")) {
            double xp = json.get("experience").getAsDouble();
            if (xp > 0) outputs.add(new Term(EconomyGraph.XP, xp));
        }
        addEnergy(schema, json, type, record.recipeType(), inputs);
        return new Conversion(record.id(), type, merge(inputs), merge(outputs), Conversion.Kind.RECIPE);
    }

    private static double resultCount(JsonObject json, String type) {
        if ((type.equals("minecraft:stonecutting") || type.startsWith("woodworks:")) && json.has("count")
                && json.get("count").isJsonPrimitive()) {
            JsonElement result = json.get("result");
            if (result != null && result.isJsonPrimitive()) return json.get("count").getAsDouble();
        }
        return 1;
    }

    private static boolean isPlainItem(JsonElement e) {
        return e.isJsonObject() && e.getAsJsonObject().has("item") && e.getAsJsonObject().get("item").isJsonPrimitive();
    }

    private static double sibling(JsonObject json, String key, double amount) {
        for (String suffix : List.of("_amount", "Amount", "_count", "Count")) {
            JsonElement e = json.get(key + suffix);
            if (e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) return amount * e.getAsDouble();
        }
        return amount;
    }

    private void shaped(JsonObject json, List<Term> inputs, List<String> singles) {
        JsonObject key = json.getAsJsonObject("key");
        Map<Character, Integer> counts = new HashMap<>();
        for (JsonElement row : json.getAsJsonArray("pattern")) {
            for (char ch : row.getAsString().toCharArray()) if (ch != ' ') counts.merge(ch, 1, Integer::sum);
        }
        for (Map.Entry<Character, Integer> e : counts.entrySet()) {
            JsonElement spec = key.get(String.valueOf(e.getKey()));
            if (spec == null) throw new Skip("shaped key missing");
            Term t = input(spec, Ctx.ITEM, "key");
            if (t == null) throw new Skip("unresolved shaped input");
            inputs.add(new Term(t.node(), t.amount() * e.getValue()));
            if (isPlainItem(spec)) for (int i = 0; i < e.getValue(); i++) singles.add(t.node());
        }
    }

    private void sequenced(JsonObject json, List<Term> inputs, List<Term> outputs) {
        Term base = input(json.get("ingredient"), Ctx.ITEM, "ingredient");
        if (base == null) throw new Skip("unresolved sequenced base");
        inputs.add(base);
        int loops = json.has("loops") ? json.get("loops").getAsInt() : 1;
        for (JsonElement step : json.getAsJsonArray("sequence")) {
            JsonObject s = step.getAsJsonObject();
            JsonArray ings = s.has("ingredients") ? s.getAsJsonArray("ingredients") : new JsonArray();
            for (int i = 1; i < ings.size(); i++) {
                JsonObject spec = ings.get(i).isJsonObject() ? ings.get(i).getAsJsonObject() : null;
                if (spec != null && s.has("keepHeldItem") && s.get("keepHeldItem").getAsBoolean()) continue;
                Term t = input(ings.get(i), spec != null && (spec.has("fluid") || spec.has("fluidTag")) ? Ctx.FLUID : Ctx.ITEM, "ingredients");
                if (t == null) throw new Skip("unresolved sequenced step input");
                inputs.add(t.scaled(loops));
            }
        }
        double total = 0;
        JsonArray results = json.getAsJsonArray("results");
        for (JsonElement r : results) total += r.getAsJsonObject().has("chance") ? r.getAsJsonObject().get("chance").getAsDouble() : 1;
        for (JsonElement r : results) {
            JsonObject o = r.getAsJsonObject();
            double weight = o.has("chance") ? o.get("chance").getAsDouble() : 1;
            Term t = output(o, Ctx.ITEM);
            if (t != null) outputs.add(t.scaled(weight / total / chanceOf(o)));
        }
    }

    private static Ctx ctxFor(String key) {
        String k = key.toLowerCase();
        if (k.contains("fluid") || k.equals("solvent") || k.equals("mix")) return Ctx.FLUID;
        if (k.contains("gas") || k.contains("chemical") || k.contains("infus") || k.contains("slurry") || k.contains("pigment"))
            return Ctx.CHEMICAL;
        return Ctx.ITEM;
    }

    private static String chemicalKindFor(String key) {
        String k = key.toLowerCase();
        if (k.contains("infus")) return "infuse_type";
        if (k.contains("slurry")) return "slurry";
        if (k.contains("pigment")) return "pigment";
        return "gas";
    }

    private static boolean looksLikeStack(JsonElement e) {
        if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            return o.has("item") || o.has("tag") || o.has("fluid");
        }
        if (e.isJsonArray() && !e.getAsJsonArray().isEmpty()) return looksLikeStack(e.getAsJsonArray().get(0));
        return false;
    }

    // ---- inputs -------------------------------------------------------------------------------------------------

    /** Parses one ingredient. Arrays are alternatives. Returns null when nothing resolves. */
    Term input(JsonElement e, Ctx ctx, String key) {
        if (e == null || e.isJsonNull()) return null;
        if (e.isJsonPrimitive()) {
            String s = e.getAsString();
            if (s.startsWith("#")) return tagTerm(s.substring(1), ctx, key, 1);
            return single(s, ctx, key, 1);
        }
        if (e.isJsonArray()) {
            List<String> nodes = new ArrayList<>();
            double amount = -1;
            for (JsonElement option : e.getAsJsonArray()) {
                Term t = input(option, ctx, key);
                if (t == null) continue;
                nodes.add(t.node());
                amount = amount < 0 ? t.amount() : Math.min(amount, t.amount());
            }
            if (nodes.isEmpty()) return null;
            return new Term(graph.alternatives(nodes), amount);
        }
        JsonObject o = e.getAsJsonObject();
        double count = countOf(o, ctx);
        String type = o.has("type") && o.get("type").isJsonPrimitive() ? o.get("type").getAsString() : "";
        if (type.equals("forge:difference") && o.has("base")) return scaled(input(o.get("base"), ctx, key), count);
        if ((type.equals("forge:compound") || type.equals("forge:intersection")) && o.has("children")) {
            JsonArray children = o.getAsJsonArray("children");
            if (type.equals("forge:intersection")) return children.isEmpty() ? null : scaled(input(children.get(0), ctx, key), count);
            return scaled(input(children, ctx, key), count);
        }
        if (type.equals("block")) return null;
        if (o.has("ingredient") && !o.has("item") && !o.has("tag") && !o.has("fluid")) {
            return scaled(input(o.get("ingredient"), ctx, key), count);
        }
        if (o.has("item") && o.get("item").isJsonObject()) return scaled(input(o.get("item"), ctx, key), count);
        if (o.has("value") && o.get("value").isJsonArray()) return scaled(input(o.get("value"), ctx, key), count);
        if (o.has("items") && o.get("items").isJsonArray()) return scaled(input(o.get("items"), ctx, key), count);
        for (String kind : List.of("gas", "infuse_type", "pigment", "slurry")) {
            if (o.has(kind) && o.get(kind).isJsonPrimitive()) return chemical(kind, o.get(kind).getAsString(), count);
        }
        if (o.has("chemical") && o.get("chemical").isJsonPrimitive()) return chemical(o.has("chemicalType") ? o.get("chemicalType").getAsString() : chemicalKindFor(key), o.get("chemical").getAsString(), count);
        if (o.has("fluid") && o.get("fluid").isJsonPrimitive()) return single(o.get("fluid").getAsString(), Ctx.FLUID, key, count);
        if (o.has("fluidTag")) return tagTerm(o.get("fluidTag").getAsString(), Ctx.FLUID, key, count);
        if (o.has("fluid_tag")) return tagTerm(o.get("fluid_tag").getAsString(), Ctx.FLUID, key, count);
        if (o.has("item") && o.get("item").isJsonPrimitive()) return single(o.get("item").getAsString(), Ctx.ITEM, key, count);
        if (o.has("id") && o.get("id").isJsonPrimitive()) return single(o.get("id").getAsString(), ctx, key, count);
        if (o.has("tag") && o.get("tag").isJsonPrimitive()) {
            // {"tag", "amount"} without "count" is a fluid stack (Tinkers, Embers), even when an item tag shares the name.
            Ctx tagCtx = ctx == Ctx.ITEM && o.has("amount") && !o.has("count")
                    && !registry.fluidTag(o.get("tag").getAsString()).isEmpty() ? Ctx.FLUID : ctx;
            return tagTerm(o.get("tag").getAsString(), tagCtx, key, count);
        }
        if (o.has("name") && o.get("name").isJsonPrimitive() && ctx == Ctx.FLUID) return single(o.get("name").getAsString(), Ctx.FLUID, key, count);
        return null;
    }

    private static Term scaled(Term t, double count) {
        return t == null ? null : t.scaled(count);
    }

    private static double countOf(JsonObject o, Ctx ctx) {
        for (String k : List.of("count", "Count", "amount")) {
            JsonElement e = o.get(k);
            if (e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) return e.getAsDouble();
        }
        return ctx == Ctx.ITEM ? 1 : 1000;
    }

    private Term single(String id, Ctx ctx, String key, double count) {
        if (ctx == Ctx.FLUID || (ctx == Ctx.ITEM && !registry.items.contains(id) && registry.fluids.contains(id))) {
            if (!registry.fluids.contains(id)) return null;
            return new Term("f:" + id, count);
        }
        if (ctx == Ctx.CHEMICAL) return chemical(chemicalKindFor(key), id, count);
        if (!registry.items.contains(id) || id.equals("minecraft:air")) return null;
        return new Term("i:" + id, count);
    }

    private Term chemical(String kind, String id, double amount) {
        Set<String> known = registry.chemicals.get(kind);
        if (known != null && !known.contains(id)) {
            for (Map.Entry<String, Set<String>> e : registry.chemicals.entrySet()) {
                if (e.getValue().contains(id)) return new Term("c:" + e.getKey() + ":" + id, amount);
            }
            return null;
        }
        return new Term("c:" + kind + ":" + id, amount);
    }

    private Term tagTerm(String tag, Ctx ctx, String key, double count) {
        switch (ctx) {
            case FLUID -> {
                List<String> members = registry.fluidTag(tag);
                if (members.isEmpty()) return null;
                return new Term(graph.choice("tf:", tag, members.stream().map(m -> "f:" + m).toList()), count);
            }
            case CHEMICAL -> {
                String kind = chemicalKindFor(key);
                List<String> members = registry.chemicalTag(kind, tag);
                if (members.isEmpty()) {
                    for (String other : registry.chemicalTags.keySet()) {
                        members = registry.chemicalTag(other, tag);
                        if (!members.isEmpty()) {
                            kind = other;
                            break;
                        }
                    }
                }
                if (members.isEmpty()) return null;
                String k = kind;
                return new Term(graph.choice("tc:" + kind + ":", tag, members.stream().map(m -> "c:" + k + ":" + m).toList()), count);
            }
            default -> {
                List<String> members = registry.itemTag(tag);
                if (members.isEmpty()) return null;
                return new Term(graph.choice("ti:", tag, members.stream().filter(m -> !m.equals("minecraft:air")).map(m -> "i:" + m).toList()), count);
            }
        }
    }

    // ---- outputs ------------------------------------------------------------------------------------------------

    private void outputs(JsonObject recipe, String key, JsonElement value, Ctx ctx, List<Term> outputs) {
        if (value.isJsonArray()) {
            for (JsonElement e : value.getAsJsonArray()) {
                if (e == null || e.isJsonNull()) continue;
                Term t = output(e, ctx);
                if (t != null) outputs.add(t);
            }
            return;
        }
        Term t = output(value, ctx);
        if (t == null) {
            if (key.equals("result") || key.equals("output") || key.equals("mainOutput")) throw new Skip("unresolved output");
            return;
        }
        double chance = 1;
        if (key.equals("secondaryOutput") && recipe.has("secondaryChance")) chance = recipe.get("secondaryChance").getAsDouble();
        if (key.equals("bonus") && recipe.has("percent")) chance = recipe.get("percent").getAsDouble() / 100.0;
        outputs.add(t.scaled(chance));
    }

    private static double chanceOf(JsonObject o) {
        if (o.has("chance") && o.get("chance").isJsonPrimitive()) return o.get("chance").getAsDouble();
        if (o.has("chance_percent")) return o.get("chance_percent").getAsDouble() / 100.0;
        if (o.has("probability")) return o.get("probability").getAsDouble();
        return 1;
    }

    Term output(JsonElement e, Ctx ctx) {
        if (e.isJsonPrimitive()) return single(e.getAsString(), ctx, "result", ctx == Ctx.ITEM ? 1 : 1000);
        if (!e.isJsonObject()) return null;
        JsonObject o = e.getAsJsonObject();
        if (o.has("nbt") || o.has("tag") && o.get("tag").isJsonObject()) {
            if (!schemas.harmlessNbt(o.has("nbt") ? o.get("nbt") : o.get("tag"))) throw new Skip("nbt output");
        }
        double count = countOf(o, ctx);
        double chance = chanceOf(o);
        Term base = null;
        for (String kind : List.of("gas", "infuse_type", "pigment", "slurry")) {
            if (o.has(kind) && o.get(kind).isJsonPrimitive()) base = chemical(kind, o.get(kind).getAsString(), count);
        }
        if (base == null && o.has("fluid") && o.get("fluid").isJsonPrimitive()) base = single(o.get("fluid").getAsString(), Ctx.FLUID, "result", count);
        if (base == null && o.has("item") && o.get("item").isJsonPrimitive()) base = single(o.get("item").getAsString(), Ctx.ITEM, "result", count);
        if (base == null && o.has("item") && o.get("item").isJsonObject()) base = output(o.get("item"), ctx);
        if (base == null && o.has("id") && o.get("id").isJsonPrimitive()) base = single(o.get("id").getAsString(), ctx, "result", count);
        if (base == null && o.has("tag") && o.get("tag").isJsonPrimitive()) {
            String tag = o.get("tag").getAsString();
            if (ctx == Ctx.ITEM && o.has("amount") && !o.has("count") && !registry.fluidTag(tag).isEmpty()) ctx = Ctx.FLUID;
            List<String> members = ctx == Ctx.FLUID ? registry.fluidTag(tag) : registry.itemTag(tag);
            if (members.isEmpty() && ctx == Ctx.ITEM) {
                members = registry.fluidTag(tag);
                if (!members.isEmpty()) ctx = Ctx.FLUID;
            }
            if (!members.isEmpty()) base = new Term((ctx == Ctx.FLUID ? "f:" : "i:") + members.get(0), count);
        }
        if (base == null && o.has("ingredient")) base = scaled(input(o.get("ingredient"), ctx, "result"), 1);
        if (base == null) return null;
        return base.scaled(chance);
    }

    // ---- energy -------------------------------------------------------------------------------------------------

    private void addEnergy(RecipeSchemas.Schema schema, JsonObject json, String type, String recipeType, List<Term> inputs) {
        int before = inputs.size();
        addStatedEnergy(schema, json, type, inputs);
        boolean powered = false;
        for (int i = before; i < inputs.size(); i++) if (inputs.get(i).node().startsWith("e:")) powered = true;
        if (powered || defaultMachineTicks <= 0) return;
        if ("minecraft:crafting".equals(recipeType) || type.startsWith("minecraft:crafting") || type.equals("minecraft:stonecutting")
                || "minecraft:stonecutting".equals(recipeType) || "minecraft:smithing".equals(recipeType) || type.startsWith("minecraft:smithing")
                || manualType.test(type)) return;
        double ticks = defaultMachineTicks;
        if (json != null) {
            for (String k : TIME_KEYS) {
                JsonElement v = json.get(k);
                if (v != null && v.isJsonPrimitive() && v.getAsJsonPrimitive().isNumber() && v.getAsDouble() > 0) {
                    ticks = v.getAsDouble();
                    break;
                }
            }
        }
        inputs.add(new Term(EconomyGraph.FURNACE_TICK, ticks));
    }

    private void addStatedEnergy(RecipeSchemas.Schema schema, JsonObject json, String type, List<Term> inputs) {
        if (FURNACE_TYPES.contains(type)) {
            double cook = json != null && json.has("cookingtime") ? json.get("cookingtime").getAsDouble()
                    : type.equals("minecraft:smelting") ? 200 : 100;
            double fuelTicks = type.equals("minecraft:smelting") ? cook : cook * 2;
            inputs.add(new Term(EconomyGraph.FURNACE_TICK, fuelTicks));
            return;
        }
        double fe = -1;
        if (json != null) {
            JsonElement energy = json.get("energy");
            if (energy != null && energy.isJsonPrimitive() && energy.getAsJsonPrimitive().isNumber()) fe = energy.getAsDouble();
            else if (energy != null && energy.isJsonObject()) {
                JsonObject eo = energy.getAsJsonObject();
                double perTick = eo.has("rfpertick") ? eo.get("rfpertick").getAsDouble() : 0;
                double ticks = eo.has("ticks") ? eo.get("ticks").getAsDouble() : 0;
                fe = perTick * ticks;
            }
            if (fe < 0 && json.has("energy_per_tick") && json.has("ticks")) {
                fe = json.get("energy_per_tick").getAsDouble() * json.get("ticks").getAsDouble();
            }
            if (fe < 0 && json.has("energyRequired") && json.get("energyRequired").isJsonPrimitive()) {
                fe = json.get("energyRequired").getAsDouble() / 2.5 * (json.has("duration") ? json.get("duration").getAsDouble() : 1);
            }
            for (Map.Entry<String, String> e : RecipeSchemas.ENERGY_KEYS.entrySet()) {
                JsonElement v = json.get(e.getKey());
                if (v != null && v.isJsonPrimitive() && v.getAsJsonPrimitive().isNumber() && v.getAsDouble() > 0) {
                    inputs.add(new Term(e.getValue(), v.getAsDouble()));
                }
            }
        }
        if (fe < 0 && schema.defaultFe() > 0) {
            double mod = json != null && json.has("energy_mod") ? json.get("energy_mod").getAsDouble() : 1;
            fe = schema.defaultFe() * mod;
        }
        if (fe > 0) inputs.add(new Term(EconomyGraph.FE, fe));
    }

    private static List<Term> merge(List<Term> terms) {
        Map<String, Double> merged = new java.util.LinkedHashMap<>();
        for (Term t : terms) if (t.amount() > 0) merged.merge(t.node(), t.amount(), Double::sum);
        List<Term> out = new ArrayList<>(merged.size());
        merged.forEach((n, a) -> out.add(new Term(n, a)));
        return out;
    }

    static JsonElement primitive(String s) {
        return new JsonPrimitive(s);
    }
}
