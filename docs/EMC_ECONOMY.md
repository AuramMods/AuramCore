# EMC economy

Status: implemented and shipped (AuramCore 1.0.320). Design changes made during implementation are listed at the end.

Auram replaces every ProjectE EMC value with one computed from how the item is obtained and processed in this pack. ProjectE defaults, `custom_emc.json`, CraftTweaker and KubeJS EMC scripts, and mod-supplied mappers are all ignored. Nobody picks individual prices. The result follows from ore rarity, recipe inputs, and the energy each processing step uses.

Condensers are the only supported EMC exchange. Other exchange items are banned at the pack level. The transmutation table should follow the same rules if it stays, but it is low priority.

The economy ships only with a new save. Existing worlds and their EMC balances are not migrated.

## Safety rule: no arbitrage

Every EMC exploit has the same shape: buy inputs from a condenser, run a recipe, and burn the outputs for more than the inputs cost. A valuation is safe when every modeled recipe satisfies

```
Σ value(outputs) ≤ Σ value(inputs) + value(energy consumed)
```

If every step satisfies this, no chain of steps can create value. Loop detection therefore becomes a per-recipe check.

Each item's value is the **cheapest way to obtain it**: gathering at its rarity value, or any recipe at inputs plus processing cost. With single-output recipes, this is the largest valuation that satisfies every inequality, and it is unique. ProjectE uses the same minimum-cost rule but lets fixed values override it. Those overrides caused the gold-nugget (1.98 → 2,048) and slime-block loops found in the 1.0.314 precision experiment.

## Architecture

```
               ┌──────────────── baked (offline, per pack update) ────────────────┐
 headless      │ worldgen census (Chunky pregen + block counts per dimension)     │
 Forge run ───▶│ loot tables: block drops (Fortune III), mob drops (Looting III), │──▶ hints
               │   chest loot × structure rarity                                  │
               │ curated hints: base unit, dimension tiers, bosses, blacklist      │
               │ JEI recipe dump for long-tail types without a server adapter      │──▶ jei-recipes.json
               └──────────────────────────────────────────────────────────────────┘
                                          │
 every server start (runtime)
   RecipeManager ──adapters──▶ economy graph ──▶ solver ──▶ quantize + repair ──▶ AuramEconomyMapper
   + world transmutation, fuels, generators, fluid containers, XP     │             (only ProjectE mapper enabled)
                                                                      └──▶ audit report (txt + HTML) + values snapshot
```

The solver runs at every server start against the recipes the server actually loaded. A baked value table would drift as soon as KubeJS or a mod update changed a recipe, and drift is where exploits come from. The inputs that are slow to produce (the worldgen census) or available only on the client (JEI) are baked per pack update and shipped as pack data under `config/auram/emc/`. Each pack commit also includes a values snapshot so price changes can be reviewed in git.

Expected size: 40–80k items and 100–200k recipe edges. A worklist fixpoint at that size should take seconds. If it doesn't, cache the result keyed by a fingerprint of the recipes and hints. A stale fingerprint triggers a re-solve and never blocks startup.

## 1. Economy graph

- **Nodes:** items (registry id, without NBT by default), fluids (per mB), tag choices, and pseudo-items: FE, Mekanism chemicals (per mB), Botania mana, Ars source, Blood Magic LP and will, Embers, PneumaticCraft air, Nature's Aura, Astral starlight, Create stress, XP.
- **Edges:** consumed inputs with quantities, catalysts (not consumed, cost 0), outputs with quantity and chance, energy costs, and source metadata (recipe id, type, mod, adapter, confidence).
- **Tag ingredients** cost their **cheapest member**, because the player can always use the cheapest one.
- **Conversions outside RecipeManager** are added explicitly:
  - ProjectE world transmutation with the Philosopher's Stone (sand ↔ glass and similar). These are free two-way conversions that force equal values. ProjectE's own mapper never modeled them.
  - Fluid containers: a bucket of X = bucket + 1000 mB of X, plus modded tanks and cells.
  - Fuels: furnace burn times and generator fuel → energy.
  - Breaking a block → its loot drops. Placing a condensed ore and mining it with Fortune is a conversion.
  - Smelting XP, grindstones (enchanted item → item + XP), and liquid-XP machines.

## 2. Recipe extraction

There are three adapter tiers, and the coverage report counts each on every run:

1. **Generic:** any `Recipe` with non-empty `getIngredients()` and `getResultItem()`. Skip `isSpecial()` recipes and recipes that copy NBT (repair, fireworks, maps, NBT-keeping smithing).
2. **Structured adapters** for recipe families that hide ingredients or carry fluids, chances, or energy. In this pack: Mekanism (every machine family, chemicals, energy = base usage × ticks), Thermal, Create (processing chances, fluids, heat), Immersive Engineering, EnderIO, Botania (mana infusion, runic altar, elven trade, petal apothecary, pure daisy), Ars Nouveau, Blood Magic, Astral Sorcery, Nature's Aura, Embers, Malum, Occultism, Industrial Foregoing, PneumaticCraft, Tinkers (melting, casting, alloying in mB), NuclearCraft, Mystical Agriculture, ExtendedCrafting, Draconic fusion, Forbidden Arcanus, Theurgy, AE2 (inscriber, charger, transform), Cyclic, Silent Gems, and the Create addons (mechanical spawner, Simple Ore Doubling, Enchantment Industry). There are about 25. Phase 0 orders them by how many unpriced items each would price.
3. **JEI fallback:** one client run exports every JEI category's input and output slot views to `jei-recipes.json`. These edges are marked low-confidence and reported separately.

**Best-case yields.** Constraints use the best output a player can configure, not the base yield. That covers Thermal augments, EnderIO grinding balls, Fortune III, Looting III, and Create Simple Ore Doubling. Chance outputs use their expected value. The audit also flags any recipe where hitting every chance would beat the condenser tax slack.

**Ore multiplication is priced in, not exempted.** Ores and raw ores remain burnable. Mekanism's 5× chain makes an ingot worth about `ore / 5 + chemicals + energy`, so ore is worth several ingots and smelting it 1:1 wastes value. Every item downstream inherits this. This is intended.

## 3. Where value enters: rarity hints

Hints are **upper bounds** on how an item is gathered. A hint never overrides a cheaper recipe route. Hints on craftable items lose to cheaper routes and are reported. A hard **pin** is reserved for a few items, such as cobblestone and water near zero. A pin that conflicts with recipes is reported as an error.

- **Worldgen census.** In a headless pack server, Chunky pregenerates a sample of about 64×64 chunks spread across biomes in every generated dimension: Overworld, Nether, End, Twilight Forest, the Aether, Ad Astra bodies, Midnight, Deeper and Darker, and others. Every block state is counted.

  ```
  v(block) = baseUnit × (abundance(stone) / abundance(block)) × dimensionTier(dimension)
  ```

  Pricing is **linear in rarity**: a block 10,000× rarer than stone is worth 10,000× more. `baseUnit` sets stone, the most abundant block, at 0.01 EMC. `dimensionTier` reflects how hard a dimension is to reach and survive. Defaults live in the hints file and can be tuned there. There are **no price targets** for diamond or any other item; their values come out of the model.

  That formula is the **underground** route: what it costs to find a buried block by digging. A block lying on the open surface has a cheaper route. The census also records, per column, the first solid block under open air and the run of the same block beneath it, up to 8 deep. In a dimension with a ceiling, it records the first floor under the roof. When at least `surfaceShare` (default 15%) of a block lies there, it may be priced by the surface route instead, whichever is cheaper:

  ```
  v_surface(block) = baseUnit × (1 + surfaceScan × 256 / surfacePerChunk(block)) × dimensionTier
  ```

  `surfaceScan` (default 1/16) is the cost, in reference-block digs, of scanning one column of open ground. A block covering every column costs about one dig, the same as the dimension's stone. A desert's sand, a dimension's topsoil or Midnight's strange sand price like stone. Ores are almost never the top block of a column, so they keep their volume-share price.
- **Block drops** come from loot tables. A block must be worth at least its **Fortune III expected drop**. Otherwise silk touch → condense → place → mine with Fortune is a loop.
- **Crops and other biologicals** use their wild abundance from the census, discounted by a configurable renewability factor.
- **Mob drops:** `danger (max health × attack damage) × spawn rarity (biome spawn weights) × dimensionTier ÷ expected drops with Looting III`. A recipe that gives a tighter bound replaces this. This is a **guess**, not a measurement, so it prices in the second solve phase (see Solver). A mob that a recipe summons (an Occultism ritual) is priced by that recipe instead, in the first phase.
- **Boss drops** use the same danger formula, with boss health and difficulty, plus a small curated list (nether star, dragon egg, elytra).
- **Structure loot** (music discs, enchanted golden apples, treasure books) is priced from chest-loot weight × structure rarity.
- **Items with no route** get **no EMC**. Before falling back to that, the solver tries every other anchor: downward inference from recipes that consume the item, loot sources, and drops.
- **Blacklist:** creative items, spawn eggs, command blocks, bedrock, and similar.

The curated hints file stays small: the base unit, dimension tiers, renewability factor, the boss list, and the blacklist.

## 4. Processing cost

A recipe's price is **inputs + processing cost**, divided by output quantity. Processing cost is energy priced in EMC. Every energy type is anchored to **coal's computed value and its burn ticks**. Coal is not given a hand-picked value; it is priced by the solver like any other item. Using coal as the reference keeps an odd fuel, whether nearly free or extremely expensive, from distorting the price of every smelting recipe and of FE.

1. **Fuel-tick price:** `p_tick = v(coal) / 1600`.
2. **Furnaces, blast furnaces, smokers:** `cost = cookTicks × p_tick`. For iron, `v(ingot) = v(raw iron) + v(coal) × 200 / 1600`. Blast furnaces and smokers cook twice as fast and burn fuel twice as fast, so the cost per item is the same. Campfires burn no fuel and add nothing.
3. **FE:** `p_FE = p_tick / FE_per_burn_tick`, where `FE_per_burn_tick` comes from **EnderIO's coal-burning generator** at its base configuration. Read the generation rate and burn-time multiplier from the pack's EnderIO config and code; don't assume them. Mods disagree on what RF means physically, so one reference generator gives consistent results. If the pack's EnderIO build has no coal generator, use Thermal's Stirling Dynamo the same way and record the choice in the report.
4. **Powered machines** of every kind: `cost = FE per operation × p_FE`. FE per operation is the recipe's energy, or the machine's base usage × ticks when the recipe specifies none. The machine type doesn't matter.
5. **Other energies,** each anchored through its fuel-burning generator and burn ticks:
   - Botania mana: Endoflame mana per burn tick.
   - Ars source: Volcanic Sourcelink.
   - Embers: ember crystal yield in the Ember Activator.
   - PneumaticCraft air: compressor fuel or FE per unit of air.
   - Blood Magic LP: from food. Food restores health, health is sacrificed for LP, so LP per health × health per food point is priced from food values.
   - Nature's Aura, Astral starlight, and Create stress have no fuel conversion. They cost 0.
6. Processing steps **stack**. Each output becomes a priced input to the next step, so long chains and rare secondary ingredients become more expensive automatically.

The solver still takes the cheapest route to each item. Energy prices are a reference convention, not the cheapest real cost: someone burning fuel cheaper than coal, or running a reactor, pays less than the convention charges. The audit reports these energy-convention gains separately (see Audit).

## 5. XP and enchantments

- **XP is a pseudo-item, priced from its cheapest source.** Smelting outputs XP (cactus → green dye + 1 XP). Create Enchantment Industry, Industrial Foregoing, and Mekanism convert liquid XP to and from items such as Bottles o' Enchanting. A fixed price like 1 XP = 1 EMC would be an exploit: smelt cheap cactus, bottle the XP, and burn the bottles.
- **Enchantments are priced from the cost of an enchanting-table roll, split across its possible results.** The roll cost is the XP levels consumed at that tier, converted to XP points, plus lapis. Each (enchantment, level) is worth `rollCost / (N × P(result))`. Rarer results are worth more, and the expected value of one roll's results equals the roll's cost. Pricing each enchantment as if it took a whole roll would make every roll profitable, because one roll yields several. Read probabilities from the live enchantment registry and Apotheosis's table stats at maximum shelf power. No extra level multiplier is applied; higher levels already cost more because they are rarer.
- **Treasure enchantments** (Mending and others not obtainable from the table) are priced from chest-loot weight × structure rarity.
- An Auram NBT processor replaces ProjectE's `EnchantmentProcessor` and uses these prices.

## 6. Solver

1. **Fixpoint:** a worklist Bellman-Ford over the hypergraph. `v(x) = min(hint(x), min over recipes producing x of cost(recipe) / quantity)`. Values only decrease, so it terminates.
2. **Multi-output and chance recipes:** byproducts are credited at their current value and the remainder is charged to the primary output, iterated to convergence. The repair pass then enforces the inequality exactly.
3. **Downward inference** for items with no hint and no producer: if `X + Y → Z` and Z has another route, then `v(X) ≥ v(Z) − v(Y)`. Use the tightest bound, iterated together with step 1.
4. **Pack dupe cycles:** a recipe cycle whose combined yield exceeds 1 duplicates items without EMC. An example is a recycling recipe that returns more ingots than the craft costs. Detect these by negative-cycle search on −log(gain), exclude them from pricing so values don't collapse toward zero, and list them separately with a recommended pack fix. EMC tuning cannot fix them.
5. **Quantize and repair:** floor to integer internal units, then run an exact integer pass. Any recipe whose outputs now exceed its inputs has its outputs lowered, repeated to a fixpoint. Values under one unit become unpriced instead of rounding up. The report lists items with less than 10 units of precision.

Internal values are `long`. ProjectE PE1.0.1 already stores player knowledge EMC as `BigInteger`.

## 7. Precision and display

- **S = 1000 internal units per displayed EMC,** a global config. Changing it requires a new world. Stone at 0.01 is 10 units, and each value can still go up to about 9.2×10¹⁵ displayed EMC.
- Values ≥ 1 display as whole numbers (2.2 → `2`). Values below 1 display two significant digits with at most three decimals: `0.xy`, `0.0xy`, `0.00x`.
- Display mixins cover ProjectE's EMC formatter, tooltips, the transmutation and condenser GUIs, ProjectE Integration's JEI display, Jade, and the AppliedE terminal if it remains.
- **No ProjectE fork.** The 1.0.314 experiment pointed to a fork because ProjectE's mapper decided which fractional prices could coexist. That decision now belongs to this solver, and ProjectE receives plain integers from one mapper. The ProjectE changes left (display and constants) fit in mixins.

## 8. ProjectE integration

- Register `AuramEconomyMapper` (ProjectE `IEMCMapper`) to set every solved value. In the pack's `config/ProjectE/mapping.toml`, disable all 22 other mappers: Crafting, CustomEMC, CustomConversion, Tag, Brewing, KubeJS, CraftTweaker, ProjectE Integration, the Tinkers mappers, NuclearCraft, and the AE2 mappers. Empty `custom_emc.json`. `docs/CRYSTALCRAFT_EMC.md` in the pack is superseded, because the census now prices those gems.
- **NBT processors:** keep Damage, StoredEMC, MekanismContents, AE2 inventory, DecoratedPot, and ArmorTrim. Replace EnchantmentProcessor as described in section 5. Keep TconEmc's Tinkers tool processor only if it remains useful once its mappers are off.

### Fixed EMC amounts are tied to diamond

ProjectE and Auram contain amounts written directly in EMC: collector and relay rates, Klein Star capacities, item and tool EMC costs, and Auram's heat thresholds and drain rate. Their real strength depends on what EMC buys, so they are expressed in **diamonds** (the computed value of `minecraft:diamond`; the reference item is configurable):

```
newAmount = stockAmount × (v_new(diamond) / 8192) × multiplier
```

- **Collectors** produce about the same diamonds per second as stock ProjectE, times a configurable output multiplier per tier plus a global one. The global default keeps the 0.5 generation cut shipped in 1.0.318, so collectors keep their tuned strength.
- **Relays, Klein Star capacities, and item and tool EMC costs** each have their own multiplier, default 1.
- **Heat:** the 200k throttle start, 1M lockout and bar ceiling, 10M radiation maximum, 560 base drain, and 5× cooling cap all scale the same way, with a heat multiplier. Behavior measured in diamonds matches 1.0.318.
- Item prices themselves are never tied this way. How diamonds, emeralds, and Klein Stars compare to each other is whatever the solver computes.

## 9. Audit and exploit report

Every solve writes `config/auram/emc/report/` (txt + HTML). `/auram emc audit` re-extracts live recipes, including after a KubeJS reload, and reruns the audit without a restart.

- **Strict exploits:** shadow prices `c(x)` are the cheapest acquisition cost of every item, including unpriced ones, starting from what EMC can buy. For each recipe, `gain = Σ v(out) / (Σ c(in) + energy at the coal convention)`. Anything above 1.0 is ranked by gain and by EMC per operation and printed as a full chain:

  ```
  1.31×  diamond (60) → Mekanism Enrichment Chamber → diamond dust (65) → Thermal Induction Smelter → enriched dust (845)
  ```

  This also catches routes through unpriced intermediates (priced → unpriced → priced), like the cracked-stone-brick route in the 1.0.314 experiment.
- **Energy-convention gains:** the same check with energy at its cheapest real source (cheapest fuel per tick, reactors, passive generation excluded). These are reported as warnings. Any above the MK2 condenser slack (`1 / 0.85 ≈ 1.18`) must be fixed.
- **Pack dupes:** cycles that duplicate items without EMC, with recipe ids and a recommended pack change.
- **Coverage:** recipes per type adapted, skipped with a reason, or JEI-only; priced versus total items per mod; and the largest unpriced items by recipe fan-out.
- **Inputs and diagnostics:** the census summary, dimension tiers, the coal and FE reference values, the diamond tie ratio, hint conflicts, low-confidence inputs, resolution warnings, and the values diff since the last snapshot.
- **Exchange paths:** every remaining way to turn items into EMC, so the pack's bans can be checked against it.

## 10. Phases

| # | Phase | Output | Done when |
|---|---|---|---|
| 0 | Census spike | Recipe counts per type, generic-adapter hit rate, inventory of EMC constants in ProjectE and Auram, exchange-path list, EnderIO coal generator numbers, Chunky census timing for one dimension | Adapter priority list written |
| 1 | Graph and generic extraction | Model, generic adapter, world transmutation, fluids, fuels, XP, `/auram emc dump` | Full-pack dump on a headless server |
| 2 | Solver core | Pure-Java module with no Minecraft dependencies: fixpoint, multi-output, tags, energies, downward inference, dupe cycles, quantize and repair | Unit tests pass, including fixtures for the three 1.0.314 loops, Fortune ore placement, sand↔glass, coal → FE → machine, smelting XP, and enchantment roll splitting |
| 3 | Hints | Census bake for every dimension, block, mob, boss and chest loot, curated hints file | Census reproducible; every hint traceable to its source in the report |
| 4 | Structured adapters and JEI fallback | ~25 adapters in priority order, JEI dump | At least 90% of obtainable, non-blacklisted items priced, or the report explains the gaps |
| 5 | Audit | Shadow prices, chains, energy warnings, dupes, coverage, HTML | Report generated on every solve |
| 6 | ProjectE integration | Mapper, pack mapper and processor configs, enchantment processor, display mixins, diamond-tied constants with multipliers | Forge smoke test passes (see Verification) |
| 7 | Tuning and deploy | Fix adapters and hints until the strict exploit list is empty | Released with `$deploy-to-modpack`, with the values snapshot committed in the pack |

Fix exploits in the model, or list them as pack dupes. Never pin an individual item's price to hide one.

## Verification

- A dedicated-server Forge probe assembles real recipes sampled from every adapter family. It runs at least one Mekanism and one Thermal machine to completion in-world, then compares ProjectE purchase and burn values. Any gain above 1.0 fails.
- A fresh world starts cleanly. The report is generated, ProjectE's only active mapper is Auram's, and solve time is measured.
- Heat and collector behavior measured in diamonds matches 1.0.318.
- Display formatting has unit tests. A client check covers tooltips, the transmutation and condenser GUIs, Jade, and JEI.

## Known limits

- "Exploit-free" covers modeled conversions only. In-world mechanics without recipe data, such as villager trades, bartering, fishing, mob farms, and Mystical Agriculture growth, remain free generation. Condenser tax and heat limit them, and the coverage report shows the gaps.
- NBT-defined items (Tinkers tools, filled backpacks, enchanted gear) are priced only through NBT processors.
- Prices change whenever recipes change. That is intended, and the values snapshot makes every change visible.

## Design changes during implementation

- **Time and power have a price (user decision, option 2 of the 2026-12-09 status report).** The first full-pack solves showed that a strict cheapest-route solve drives bulk materials to about zero in this pack: cobblestone generators, Create Ore Excavation's infinite veins (lava and free rotational power), Mystical Agriculture essence, Theurgy reformation and Botania infusion all make materials from next to nothing. Stone, iron and coal fell below 0.001 EMC, diamond to 0.4, and 1000 FE to 0.00003. The fix chosen:
  - One furnace burn tick is pinned to **coal's gathering value** (its best non-silk ore drop, from rarity) ÷ 1600 × `energy.coalAnchor` (default 1). The solved coal price is not used: it follows the free generators down.
  - Every machine recipe that states no energy input (FE, mana, source, LP, furnace ticks) is charged its processing time in burn ticks: the first of `processingTime`, `duration`, `time`, `ticks` and similar keys, else `time.defaultTicks` (100). Crafting-table, stonecutter and smithing recipes and the `time.manualTypes` patterns (cutting boards, Tinkers stations, the arcane workbench and similar) are done by hand and cost nothing.
  - Fuels worth less than the energy they burn into are **energy farms**: automation turns time into value at the energy price, like a collector. They are listed in the report and are not strict exploits. FE, mana and source keep their fixed ratios to the burn tick (EnderIO Stirling 12 FE per burn tick).
  - This replaces the earlier interim rule (energy = cheapest fuel per tick), which let a water-fed fuel loop make energy free.
  - Fuel burns that turn into more than 1/0.85 of the fuel's published value at the pinned tick price are **cut** from the model and listed under "Energy farms" in the report. Burns within that slack are energy-convention warnings. The audit treats any remaining fuel burn above the slack as a strict exploit. Cutting a burn changes no other value, because the tick is pinned.
  - Evidence for the coal anchor over a cheaper tick (full pack, 2026-12-09):
    - Coal anchor: tick 0.00107; stone 0.01, coal 0.08, iron 0.144, diamond 0.825, netherite 18.3. Solve 11.6 s, 0 strict exploits, 88.0% coverage, 2,813 fuel burns cut as energy farms. Lava buckets and wood burn for up to about 16 times their value.
    - Tick at the cheapest hand-gathered fuel (`energy.price: cheapestFuel`, kept as an option): lava buckets set the tick at 6.4e-5. Ore excavation, Theurgy incubation and other free generators then make diamond 0.044, iron 0.008 and coal 0.008. 2,601 machine-made fuels still exceed the slack.
    - Letting the solver float the tick: 408 s and 14,681 cut recipes, because every machine recipe joins one cycle with the fuels.
    - Iterating the tick down to a fixpoint collapses it to 1e-16 or lower, because tree farms, insolators and other near-perpetual fuel routes keep undercutting it.
- **Solver robustness (2026-12-09 live runs).**
  - Repair lowers only gains above `1 + 2e-6`, the same tolerance the fixpoint settles to and the audit uses. A tighter threshold (1e-9) ratcheted loops the fixpoint had left within 1e-6. Everything downstream then got lowered until the 41-lowering limit cut whatever recipe touched it last: 5,911 innocent recipes in one attempt (coverage 80.4%). Loops traced during repair are cut at that same threshold, and repair no longer cuts a recipe only because it passed a lowering on.
  - The publisher's integer pass lets a multi-output recipe price only the outputs the model priced through it. Fresh leftover pricing on the grid found byproduct routes the model never used. A Tinkers blood cake returning a bucket priced the bucket at 0.0007 EMC, and molten iron and iron followed through bucket emptying.
  - Recipes are solved in id order, so prices do not change with datapack load order. Results still depend on which dupe loops get cut, so other orders give somewhat different (still exploit-free) prices.
- **Cache.** The published values and enchantment prices are cached in `config/auram/emc/cache/economy.json.gz` under a SHA-256 fingerprint of everything the solve reads: recipe rows, items, tags, registries, hints, census files, the AuramCore version and a format number. Recipes are hashed by their source JSON where one was captured, not by what the live recipe object reports, and tags, registries and items are hashed in sorted form, so the fingerprint is the same across restarts. AuramCore's rock recipes are rolled with fixed loot seeds for the same reason. A start whose inputs match loads the cache instead of solving (about 12 s saved; verified on consecutive starts). Any change re-solves, and a broken cache just re-solves. `/auram emc audit` and the probe always solve fresh.
- **Measured before guessed (2026-12-10).** The 1.0.320 values priced diamond at 0.22 and Atum's surface sand at 0.24, so 64 sand bought 70 diamonds. Two causes:
  - Diamond's price came from a guess. Occultism's possessed shulker never spawns naturally, so its kill got the no-spawn placeholder (6 EMC). Its spire trim template drop then melts in a Tinkers smeltery into 5 diamonds' worth of molten diamond. The cheapest-route rule let that guess cap diamond and everything tied to it.
  - Surface blocks were priced by volume share. Atum sand is 12× rarer than limestone by volume, so it got 12× limestone's price, although it covers the surface.
  - Fixes:
    - Blocks on the open surface price like the dimension's stone (the surface route in section 3).
    - The solve runs in two phases. Phase 1 uses only measured sources: census blocks, recipes and the fixed energy price. Summoning rituals are recipes for a kill. Phase 2 adds the guesses: unsummoned mob kills, boss shares and chest loot. A guess can only price what phase 1 could not reach. Guess-priced items are then raised to what they can be turned into. Raising a guess is not a loop risk, because no one can buy a kill or a chest roll with EMC; it only makes a farm pay more.
    - Occultism rituals with `entity_to_summon` produce one kill of that mob (`m:<entity>`) rather than their display result. Possess-shulker is a recipe for a shulker, whose drops price its shells.
    - **Multiplier loops.** With the guesses gone, diamond fell to the pack's own multiplier: 7 iron and 1 diamond craft an Upgradable Tools diamond upgrade, which smiths any chestplate plus a diamond into a diamond chestplate, which a Tinkers smeltery melts into 8 diamonds. A loop like this never shows a gain at its own fixpoint: the cheapest-route solve just lowers diamond until the loop breaks even. After phase 1, the route graph (each priced node pointing at the inputs of the conversion that priced it) is split into strongly connected groups. A group that also takes value from outside is a multiplier. One conversion per group is cut: a disassembly step (melting, crushing, recycling) if there is one, then machines, then crafting, and placing blocks or filling buckets last. Then phase 1 solves again, up to 12 rounds. The report lists every cut loop. In the pack, these loops remain free generation.
    - **Free generators.** Recipes that mine an infinite world source (Create Ore Excavation drills, Industrial Foregoing laser drills, Occultism miners, Embers excavation, Immersive Engineering mineral veins, mob spawners: `generatorTypes` in the hints file), and any recipe whose every input is energy or a free fluid, are deferred to phase 2 like loot. One that makes more than 1/0.85 of its energy's worth at the final prices is cut and listed, like an energy farm.
    - The publisher's integer pass keeps the same order. A conversion with an input priced in phase 2, or one deferred to phase 2, may not lower a phase-1 value. When a raised guess and a stale forward guess contradict a recipe, the stale one is withdrawn. Items the model withdrew stay unpriced in the pass. The pass re-derives every node the model did not bound, so it used to price Aether gravitite again from its ore. That carried the cheap guess through a gravitite jukebox, which Cyclic crushes into a diamond, and the published diamond fell to 2.8 against 10.4 solved.
  - The report gains a **sanity** section. It lists each dimension's surface blocks against its stone and how many diamonds a stack of the dearest bulk surface block buys. It also lists every ore product priced under a tenth of its ore's gathering value, with the chain that undercut it.
- **ProjectE damage processor.** Stock ProjectE values a damageable item at `(maxDamage - damage + 1) / maxDamage` of its price, so a fresh flask or tool burns for more than it costs to craft. The Forge probe found this at up to 2x (a Tinkers slime helmet). A mixin makes it `(maxDamage - damage) / maxDamage`.
- **One audit list.** Shadow prices already price energy at its cheapest source, so the strict list and the energy-convention list are the same check.
- **Treasure enchantments** use the table probability their rarity weight would give, split evenly across levels. Chest loot rolls random enchantments, and the census key for an enchanted book does not record which one it was, so chest weight cannot separate Mending from Unbreaking. Levels the level-30 roll never yields are filled so that two of level l are always worth at least one of level l+1 (no anvil gain).
- **Block nodes.** Rarity hints sit on `b:<block>` (a block in the world). Placing an item and breaking it with each census tool are conversions, so Fortune III and silk-touch drops bound every ore and its drops without special cases.
- **Mob and chest units** are hint-file constants (`mobs.unit`, `chests.unit`) scaled by danger, spawn rarity and dimension tier. They are the only hand-set magnitudes besides `baseUnit`; no item has a price target.
- **NBT outputs** count as producers of the plain item unless the NBT carries something an NBT processor values (enchantments, stored EMC, contents, trims, sherds, potions, affixes). ProjectE prices any other NBT at the plain item's value.
- **Recipe JSON capture.** Datapack JSON is captured at `RecipeManager.apply` and KubeJS output at `RecipesEventJS.createRecipe`, so scripted recipes are read from their final JSON. JEI is not needed: 98% of recipes have JSON. Recipe types built only in code (NuclearCraft manufactory) are reported as coverage gaps.
- **Display** goes through one replaced `Constants.EMC_FORMATTER` and `TransmutationEMCFormatter`, which covers every ProjectE screen, tooltip and its Jade/TOP/WTHIT lines. Enchantment prices and the precision scale reach clients through the `auram:emc_economy` channel, because ProjectE's sync only carries item values.

