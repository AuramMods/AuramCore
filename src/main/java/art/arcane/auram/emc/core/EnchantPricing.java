package art.arcane.auram.emc.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Prices enchantments from the enchanting table. One level-30 book roll costs its XP and lapis; each
 * possible (enchantment, level) result is worth {@code rollCost / (N × P(result))}, so the expected value
 * of a roll's results equals its cost and rarer results are worth more. P comes from simulating the
 * vanilla selection algorithm.
 *
 * <p>Levels the roll never yields are priced so anvil combining never gains: {@code v(l) ≥ v(l+1) / 2}.
 * Enchantments the table cannot give (treasure, non-book) use the table probability their rarity weight
 * would have, split evenly across levels. Chest loot does not record which enchantment a random book
 * holds, so that is the closest data-driven anchor.</p>
 */
public final class EnchantPricing {
    private static final int TRIALS = 400_000;

    public final Map<String, double[]> values = new LinkedHashMap<>();
    public final Map<String, String> basis = new LinkedHashMap<>();
    private final Map<String, Integer> minLevels = new HashMap<>();
    /** chance that one roll's result includes each "enchantment@level" */
    public final Map<String, Double> probability = new LinkedHashMap<>();
    public double rollCost;
    public int results;
    public int xpPerRoll;

    public static int xpForLevels(int from, int to) {
        int total = 0;
        for (int l = from; l < to; l++) total += l >= 30 ? 112 + (l - 30) * 9 : l >= 15 ? 37 + (l - 15) * 5 : 7 + l * 2;
        return total;
    }

    public EnchantPricing compute(List<CensusData.Enchant> enchants, double xpValue, double lapisValue, int rollLevel, int levelsConsumed, int lapisPerRoll) {
        xpPerRoll = xpForLevels(rollLevel - levelsConsumed, rollLevel);
        rollCost = xpPerRoll * xpValue + lapisPerRoll * lapisValue;
        List<CensusData.Enchant> table = new ArrayList<>();
        for (CensusData.Enchant e : enchants) if (!e.treasure() && e.discoverable()) table.add(e);
        Map<String, Integer> counts = new HashMap<>();
        Random random = new Random(0xA11A);
        for (int t = 0; t < TRIALS; t++) {
            for (String pick : roll(table, rollLevel, random)) counts.merge(pick, 1, Integer::sum);
        }
        results = counts.size();
        counts.forEach((k, n) -> probability.put(k, n / (double) TRIALS));
        int totalWeight = 0;
        for (CensusData.Enchant e : table) totalWeight += e.weight();
        for (CensusData.Enchant e : enchants) {
            int levels = e.maxLevel() - e.minLevel() + 1;
            double[] v = new double[levels];
            boolean any = false;
            for (int l = 0; l < levels; l++) {
                Integer n = counts.get(e.id() + "@" + (e.minLevel() + l));
                if (n != null && results > 0) {
                    v[l] = rollCost / (results * (n / (double) TRIALS));
                    any = true;
                }
            }
            if (!any) {
                double p = totalWeight <= 0 ? 0 : e.weight() / (double) totalWeight / levels;
                double base = p <= 0 || results == 0 ? 0 : rollCost / (results * p);
                for (int l = 0; l < levels; l++) v[l] = base;
                basis.put(e.id(), e.treasure() ? "treasure: table weight " + e.weight() : "not from the table: weight " + e.weight());
            } else basis.put(e.id(), "table roll");
            // fill unreached levels from above and keep two of level l worth at least one of level l+1
            for (int l = levels - 1; l >= 0; l--) {
                if (v[l] <= 0 && l + 1 < levels) v[l] = v[l + 1] / 2;
                if (l + 1 < levels) v[l] = Math.max(v[l], v[l + 1] / 2);
            }
            for (int l = 0; l < levels; l++) if (v[l] <= 0) v[l] = Double.NaN;
            values.put(e.id(), v);
            minLevels.put(e.id(), e.minLevel());
        }
        return this;
    }

    /** Vanilla EnchantmentHelper.selectEnchantment for a book (enchantability 1), then the table's book trim. */
    static List<String> roll(List<CensusData.Enchant> table, int rollLevel, Random random) {
        int level = rollLevel + 1 + random.nextInt(1) + random.nextInt(1);
        float f = (random.nextFloat() + random.nextFloat() - 1.0F) * 0.15F;
        level = Math.max(1, Math.round(level + level * f));
        List<Object[]> available = new ArrayList<>();
        for (CensusData.Enchant e : table) {
            for (int l = e.maxLevel(); l >= e.minLevel(); l--) {
                int[] cost = e.costs().get(l - e.minLevel());
                if (level >= cost[0] && level <= cost[1]) {
                    available.add(new Object[]{e, l});
                    break;
                }
            }
        }
        List<Object[]> picks = new ArrayList<>();
        if (available.isEmpty()) return List.of();
        picks.add(weighted(available, random));
        while (random.nextInt(50) <= level) {
            CensusData.Enchant last = (CensusData.Enchant) picks.get(picks.size() - 1)[0];
            available.removeIf(o -> {
                CensusData.Enchant e = (CensusData.Enchant) o[0];
                return e == last || last.incompatible().contains(e.id()) || e.incompatible().contains(last.id());
            });
            if (available.isEmpty()) break;
            picks.add(weighted(available, random));
            level /= 2;
        }
        if (picks.size() > 1) picks.remove(random.nextInt(picks.size()));
        List<String> out = new ArrayList<>(picks.size());
        for (Object[] p : picks) out.add(((CensusData.Enchant) p[0]).id() + "@" + p[1]);
        return out;
    }

    private static Object[] weighted(List<Object[]> options, Random random) {
        int total = 0;
        for (Object[] o : options) total += ((CensusData.Enchant) o[0]).weight();
        int r = random.nextInt(Math.max(1, total));
        for (Object[] o : options) {
            r -= ((CensusData.Enchant) o[0]).weight();
            if (r < 0) return o;
        }
        return options.get(options.size() - 1);
    }

    public int minLevel(String enchantment) {
        return minLevels.getOrDefault(enchantment, 1);
    }

    /** EMC value of one enchantment level, or NaN when it has none. */
    public double value(String enchantment, int level) {
        double[] v = values.get(enchantment);
        if (v == null) return Double.NaN;
        int index = Math.min(v.length - 1, Math.max(0, level - minLevels.getOrDefault(enchantment, 1)));
        return v[index];
    }
}
