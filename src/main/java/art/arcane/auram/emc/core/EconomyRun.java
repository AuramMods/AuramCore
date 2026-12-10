package art.arcane.auram.emc.core;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.Consumer;

/** One full pipeline run: graph, hints, solve, enchantments, publish, audit and report. */
public final class EconomyRun {
    public final EconomyModel model;
    public EnchantPricing enchants;
    public Publisher publisher;
    public Audit audit;
    public ReportWriter report;
    public long totalMillis;

    public EconomyRun(RegistryIndex registry, CensusData census, HintConfig config) throws IOException {
        this.model = new EconomyModel(registry, census, config, RecipeSchemas.load());
    }

    /** Feeds recipes, solves and audits. {@code recipes} pushes every record into the given sink. */
    public EconomyRun run(Consumer<Consumer<RecipeRecord>> recipes) {
        long start = System.nanoTime();
        recipes.accept(model::addRecipe);
        model.addImplicit();
        model.solve();
        var e = model.config.enchanting;
        enchants = new EnchantPricing().compute(model.census.enchantments, model.value(EconomyGraph.XP), model.value("i:minecraft:lapis_lazuli"),
                (int) HintConfig.num(e, "rollLevel", 30), (int) HintConfig.num(e, "levelsConsumed", 3), (int) HintConfig.num(e, "lapisPerRoll", 3));
        publisher = new Publisher(model);
        publisher.publish();
        audit = new Audit(model, publisher).run();
        report = new ReportWriter(model, publisher, audit, enchants);
        totalMillis = (System.nanoTime() - start) / 1_000_000;
        return this;
    }

    public Map<String, Long> values() {
        return publisher.units;
    }

    public void writeReport(Path dir) throws IOException {
        report.write(dir);
    }
}
