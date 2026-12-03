# World generation benchmarks

The fixture runs the production-mapped smoke mod on a dedicated Forge server with a disposable world. It uses the pack's ServerPackCreator export, real spawn preparation and the normal asynchronous chunk ticket pipeline. Fresh worlds and frozen pack inputs are shared across comparisons by configuration and seed.

Build only the benchmark and production jars so the build never installs a test artifact:

```sh
./gradlew reobfJarJar reobfSmokeTestJar
python3 tools/performance_smoke.py --no-build --mode worldgen-bench \
  --java /path/to/java17 --libraries /path/to/forge-libraries \
  --server-template /path/to/private/server-export --runtime-parent /path/to/runs \
  --seed 104729 --xms 4G --xmx 10G --no-mixin-export \
  --java-arg=-XX:ActiveProcessorCount=4 --java-arg=-Dauram.smoke.stageTimings=true
```

Use a four-CPU VM or server and run comparisons sequentially. Each run measures world loading to spawn-ready and the spawn preparation call separately. It collects individual cold-chunk request-to-FULL latencies for 48 targets beginning at chunk (88, 88), with at most 12 requests pending. Override the dimension with `-Dauram.smoke.dimension=aether:the_aether` or `-Dauram.smoke.dimension=minecraft:the_nether`. The spawn region always uses the Overworld. The fixture records worker CPU and the counted stages separately for startup and the cold workload. The timing includes overhead from the smoke hooks equally in both arms.

The first cycle adds `-Dauram.smoke.aquiferReuse=true` to count existing per-sampler hits, time actual scans, and observe exact repeated integer results across independent samplers. The observation table is bounded and collisions can undercount repeats. Blended samplers are excluded from reuse counts. The observer always executes the original query and does not modify its output. Use stage timings without the detailed observer for throughput comparisons.

```sh
python3 tools/worldgen_bench_summary.py /path/to/run-1 /path/to/run-2
python3 tools/compare_saved_chunks.py /path/to/run-1/world /path/to/run-2/world \
  --positions /path/to/run-1/worldgen-chunks.csv --output /path/to/parity.json
```

Point the comparator to the corresponding dimension directory when measuring another dimension. It decodes canonical biome and block palettes, including fluid blocks and waterlogged states, and compares complete structure starts and saved fluid ticks. In full-pack comparisons, establish baseline repeatability before attributing differences to a patch.

## Full-CPU Chunky pregen

Use `chunky-bench` for sustained FULL throughput, rather than comparing it with the 48-chunk latency run above. Run one arm at a time with the same JVM, pack template, seed, heap and Chunky request limit. Leave `ActiveProcessorCount` unset. Keep a JFR recording for each arm.

```sh
python3 tools/performance_smoke.py --no-build --mode chunky-bench \
  --java /path/to/java17 --libraries /path/to/forge-libraries \
  --server-template /path/to/private/server-export --runtime-parent /path/to/runs \
  --baseline-jar /path/to/core-variant.jar --smoke-jar /path/to/smoke.jar \
  --seed 104729 --xms 10G --xmx 20G --no-mixin-export --timeout 2400 \
  --java-arg=-Dchunky.maxWorkingCount=192 --java-arg=-Dauram.smoke.stageTimings=true \
  --java-arg=-XX:StartFlightRecording=settings=profile
```

The clock starts with the first new Overworld FULL chunk. Warmup is 60 seconds and the measurement window is at least 300 seconds. `chunky-bench.json` counts only new FULL chunks in the selected area and reports wall time, worker CPU and Overworld serial mailbox occupancy. Occupancy measures time inside each actual task, including the portion of an active task inside the window. It excludes other dimensions and empty queue polls. The earlier drain-boundary probe sometimes reported more than 100%; its occupancy figures are not comparable.

Read the JFR for the same UTC window as the chunk counter. The output counts inclusive and self samples on `Worker-Main` threads and reports truncated stacks. Sample counts are not CPU durations.

```sh
java tools/WorldgenWindowProfile.java /path/to/profile.jfr \
  "$(jq -r .window_started_at /path/to/chunky-bench.json)" \
  "$(jq -r .window_ended_at /path/to/chunky-bench.json)"
```

Add `--hotspots` to print the ten most sampled leaf methods for each target to stderr. Stdout keeps the same summary CSV format.

An instrument check on this M4 Max used the original 50-request cap and a 60-second command-based warmup. AuramCore 1.0.288 generated 1,026 FULL chunks in 300.041 seconds (3.420 chunks/s) at 99.03% occupancy. The first FULL chunk arrived after warmup, so this run is not a steady-state baseline.

The unchanged full server export and AuramCore 1.0.288 gave the following two steady controls on the M4 Max with 16 available processors, 192 pending requests, and no parity-only ordering flags:

| Run | FULL chunks | Window (s) | FULL chunks/s | Overworld mailbox occupied |
| --- | ---: | ---: | ---: | ---: |
| Control 1 | 2,399 | 300.048 | 7.995 | 98.62% |
| Control 2 | 2,467 | 300.047 | 8.222 | 98.03% |

The controls differ by 0.227 FULL chunks/s. The first control's 26,594 worker JFR samples included density mapping (27.63%), Puffish biome dithering (4.82%), vertical layer scans (3.69%), Dreamtinker scatter ore (3.44%), sculk patches (2.61%), and Quark deferred features (1.52%). Treat these as inclusive sample shares, not CPU time. About half the sampled stacks were truncated.

With only the pack's fossil tag override, the same Core jar generated 2,031 FULL chunks in 300.003 seconds, or 6.770 FULL chunks/s, with 98.40% mailbox occupancy. This single arm was slower than both controls. Its profile still sampled `NetherFossilStructure` in 0.98% of worker stacks against 1.06% and 1.09% in the controls. Those profiles include all worker dimensions; they do not show which biome tags the Overworld actually used.

The full-pack `terrainreuse` fixture with `-Dauram.smoke.checkFossilTag=true` verified the loaded registry rather than reading the override file. The tag contained `minecraft:soul_sand_valley`, `biomesoplenty:dryland`, both Incendium biomes, and both Astral Dimension biomes. Neither Nyctophobia biome remained. Pack commit: `a9b385d2`.

The cumulative pooling arm (fossil override and `reuseTerrainNoise` only) generated 3,766 FULL chunks in 300.048 seconds: 12.551 FULL chunks/s at 98.09% mailbox occupancy. Density mapping accounted for 5,380 of 29,986 worker samples (17.94%), compared with 7,349 of 26,594 (27.63%) in Control 1. It still spent almost the entire window inside the serial queue.

Adding `reuseChunkNoise` generated 3,335 FULL chunks in 300.005 seconds: 11.116 FULL chunks/s at 98.67% mailbox occupancy. Density mapping fell to 2,528 of 28,317 worker samples (8.93%), but throughput was lower in this single run. Each run reaches a different set of chunks in the same fixed time, so this does not isolate the cost of the toggle.

Adding the original `prefilterStructureBiomes` scan generated 721 FULL chunks in 300.048 seconds: 2.403 FULL chunks/s at 99.75% mailbox occupancy. Time to the first FULL chunk rose from 43.188 to 217.717 seconds. The scan was present in 15,207 of 22,352 worker samples (68.03%), with a Perlin noise leaf in 14,081 of those samples. Rejecting a structure could cost an entire chunk's climate sampling on the serial queue even after terrain probes became cheaper.

Adding `parallelWorldgen` raised the cumulative rate to 13.994 FULL chunks/s, with 4,199 chunks in 300.047 seconds and 85.72% mailbox occupancy. Adding `surfaceBiomeCache`, `protoChunkBounds`, `directLayerScan` and `reuseRouterWrappers` raised it to 20.577 FULL chunks/s, with 6,174 chunks in 300.049 seconds and 81.15% mailbox occupancy. Both arms used 16 available processors and 192 pending requests. The latter cleared the five-minute target without a density bytecode compiler. These cumulative runs do not isolate individual gains.

The exact WS6 window had 74,536 worker samples, 53,926 with truncated stacks. The structure biome scan appeared in 44,304 samples, and 40,023 of them ended in Perlin noise. Density mapping appeared in 192 samples and surface dithering in 342. The serial feature targets had these remaining costs:

| Feature path | Inclusive samples | Leading sampled leaves |
| --- | ---: | --- |
| Dreamtinker scatter ore | 2,584 | Chunk palette reads, the existing tag predicate wrapper and its maps |
| Sculk patches | 1,175 | Chunk palette reads and sculk vein placement checks |
| Quark deferred features | 817 | Perlin noise and chunk palette reads |
| Count on every layer | 652 | Chunk palette reads and fluid state checks |

These are worker sample counts, not per-feature CPU times. This result establishes the residual hotspots after the shared layer, surface and chunk changes. The scatter fixture exercises placement and random draws against a test world proxy, so it does not validate a new fast path for the real `WorldGenRegion`.

## Aquifer probe pilot

The first production-mapped observer run completed all 48 cold FULL targets on the four-vCPU VM using AuramCore 1.0.20. Cold starts, noise fill and carving spent 36.85 s, 35.17 s and 9.39 s of thread CPU in the original preliminary scans respectively. Those scans accounted for 46%, 49% and 66% of their measured stage CPU. The observer found 3,722 repeat scans during starts, 2,324 during noise fill and 535 during carving. All observed repeat heights matched exactly.

This initial run used a packed coordinate hash that made adjacent diagonals collide. The repeat counts demonstrate reuse but understate its rate. The probe now mixes the 64-bit coordinates before looking up the observation slot. The staged timings include observer overhead and cannot establish candidate throughput. Ksyxis completed spawn-region preparation in about 0.16 s. The separate Forge Done timer was 132.38 s. A thread dump after that timer showed WorldEdit building its block-state index before cold requests began.

The corrected probe completed 48 cold FULL targets and recorded 65.02 s of preliminary scan CPU. It observed 36,617 repeat scans out of 47,369 in structure starts, 27,549 out of 29,502 in noise fill, and 8,334 out of 8,738 in carving. The repeat rates were 77%, 93%, and 95%. Carving and noise fill saw most repeat scans last computed by a different worker. All repeat heights agreed. The largest remaining opportunities are shared by the three stages.

Comparing saved output from both original-jar runs found 42,770 differing blocks out of 13,369,344, and biome differences in 25 of 48 chunks. All saved structure starts and fluid ticks agreed. The exact height oracle and deterministic target-specific fixtures supplement comparison of the full pack.

## Exact aquifer surface-height reuse

The cache stores integer preliminary heights in a bounded table owned by the seeded `RandomState`. Each sampler uses its own noise graph and local caches. Reuse requires enabled aquifers, an unblended sampler, matching effective height settings, and a supported preliminary density graph.

Use the same hashed smoke jar and four-CPU settings on both arms. The oracle explicitly recomputes every observed preliminary height and should run separately from throughput measurement:

```sh
python3 tools/performance_smoke.py --no-build --mode aquiferparity \
  --java /path/to/java17 --libraries /path/to/forge-libraries \
  --baseline-jar /path/to/core-variant.jar --smoke-jar /path/to/smoke.jar \
  --with-mod tectonic --with-mod lithostitched --no-mixin-export \
  --java-arg=-XX:ActiveProcessorCount=4 --java-arg=-Dauram.smoke.verifyAquiferHeights=true
```

Compare `aquifer-parity.txt` for the seeded height fingerprint, `aquifer-fallback-parity.txt` for blended and unsupported sampler cases, and `worldgen-stage-cpu.csv` for lookups, hits, and verified heights. For an independent saved-world replay, use `worldgen-bench` with the same mods plus `bettercaves` and `ksyxis`. Keep the oracle enabled on both variants and compare the saved region files.

The full-pack run order was candidate, control, control, candidate. All runs used seed 104729, 48 cold FULL targets, and the same four-CPU limits and instrumentation.

| Run | World load to spawn-ready (s) | Cold FULL chunks/s | p95 chunk-ready (s) | Cold starts CPU (s) | Cold noise CPU (s) | Cold carving CPU (s) |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Control A1 | 81.11 | 0.544 | 69.95 | 49.30 | 40.89 | 9.51 |
| Candidate B1 | 59.09 | 0.487 | 90.36 | 51.17 | 19.31 | 3.00 |
| Control A2 | 71.38 | 0.302 | 136.42 | 95.14 | 37.95 | 8.76 |
| Candidate B2 | 44.02 | 0.305 | 136.53 | 69.38 | 40.84 | 6.39 |

World load to spawn-ready improved by 22.02 and 27.36 seconds. The same 529 startup structure tasks used 30.69 and 26.01 seconds of worker CPU on the controls and 17.88 and 14.25 seconds on the candidates. Cold carving CPU improved in each pair. Cold throughput, p95 and cold noise CPU varied across pairs. The candidate shared cache hit 73–74% of cold start lookups and 94–96% of cold noise and carving lookups.

The two identical full-pack controls yielded 45,426 block differences across 13,369,344 positions, and biome differences in 25 of 48 chunks. Their structure starts and fluid ticks matched. The first full-pack candidate replay differed in 55,127 block states and 31 biome palettes against the first control. The Trek fort at chunk (93, 91) was present in both controls. At its projected start (1480, 80, 1463), the saved biome was `biomesoplenty:field` in the controls and `environmental:pine_barrens` in the first candidate. The fort's biome tag admits the field and excludes pine barrens. The second candidate matched every saved biome, structure start, and fluid tick from the first control, with 24,726 block differences. The fixture option `-Dauram.smoke.orderBlueprintSlices=true` can hold the order of Blueprint's weighted biome slices fixed across a separate full-pack replay.

The minimal fixture with Tectonic, Lithostitched and Better Caves agreed with the uncached oracle on 23,233 height checks in each arm. All 16 saved biome palettes, structure starts and fluid tick lists matched. The 128 block-state differences out of 1,572,864 positions were concentrated in stone variants, dripstone, ore and foliage. The separate direct fallback replay matched three seeds and confirmed zero shared lookups for the clipped height range, legacy terrain blending and an unfamiliar Y-dependent density function.

With Blueprint's weighted slice order fixed in the test mod, the full-pack replay matched all 16 biome palettes, complete structure starts and fluid tick lists. Both arms placed the same five-piece Trek fort. The control and candidate verified 94,995 and 87,444 uncached heights respectively with zero mismatches. The saved blocks still differed at 8,637 of 4,456,448 positions, including ore and foliage.

Use `--java-arg=-Dauram.smoke.compareBeforeDecoration=true` in the minimal replay to isolate saved output after terrain, surface and carving. The smoke mod then skips decoration in the disposable worlds. This replay matched all 1,572,864 block states, biome palettes, complete structure starts and fluid ticks across all 16 chunks.

The cold JFR recordings contained 715 and 738 Better Caves stack samples across the controls and 311 and 401 across the candidates. Preliminary height queries accounted for 445 and 445 control samples and 20 and 33 candidate samples. The residual samples were dominated by Better Caves noise evaluation. The overlap accounts for the observed reduction without an independent carver change.

## Better Caves liquid lookups

The `bettercaves-lookup` fixture measures hits in the installed Better Caves 2.0.7 table with `--with-mod bettercaves`. Sixteen seeded chunk coordinates straddle zero. All returned table identities and the fingerprint of the fluid states and altitudes matched. The warmed median cache-hit cost dropped from 12.13 to 7.79 ns. The p95 moved from 12.17 to 11.80 ns. The fixture reuses its lookup keys to isolate the map hot path.

Two independent replays with Tectonic, Lithostitched and Better Caves each matched all 48 saved chunks, 4,718,592 block states, biome palettes, structure starts and fluid ticks after excluding decoration in both arms. Fresh FULL throughput varied between 2.12 and 10.87/s in the controls and between 7.46 and 7.89/s in the candidates. These runs establish parity and lower lookup cost. The overall throughput effect varies across replays.

## Aether Bronze Dungeon terrain probes

Use the `bronzeparity` fixture with `--with-mod aether` to compare the immediate aquifer baseline, the tunnel and room changes alone, and the combined variant with the four-corner search. The test calls Aether's structure code across 192 positions on three seeds. Its comparison includes placement decisions, start coordinates, serialized piece content, RNG draw counts, and the next RNG value. It canonicalizes piece ordering because Aether builds from identity-keyed adjacency maps. All six matched trials produced 23 accepted starts and the same 665 pieces.

| Variant | Median candidate search CPU in each trial (ms) | Median accepted dungeon CPU (ms) | Median rejected dungeon CPU (ms) |
| --- | --- | --- | --- |
| Aquifer baseline | 5.75, 6.00 | 13.06, 13.90 | 5.73, 5.67 |
| Tunnel and room probes | 5.59, 5.26 | 5.58, 5.89 | 5.59, 5.25 |
| Tunnel, room and four-corner probes | 2.43, 2.24 | 10.61, 6.28 | 2.16, 2.14 |

The combined variant preserves the inclusive vertical bounds, probe order and original thickness and tie rules. The largest benefit from the four-corner change is for rejected starts.

## TerraBlender region IDs

The `regionparity` fixture runs seeded biome fills on a dedicated server with four CPUs. Use `--with-mod terrablender --with-mod deep_aether --java-arg=-Dauram.smoke.dimension=aether:the_aether` for Aether and `--with-mod terrablender --with-mod biomesoplenty --java-arg=-Dauram.smoke.dimension=minecraft:the_nether` for the Nether. Enable `auram.smoke.stageTimings` and `auram.smoke.targetWorldgen` on both arms to measure locks. Each run compares 49,152 biome positions across 48 chunks. All four fingerprints matched within each dimension.

| Dimension | Baseline median wall time per 48 fills (ms) | Candidate median wall time (ms) | Baseline read-lock acquisitions | Candidate read-lock acquisitions | Aggregate off-CPU acquisition time baseline → candidate (ms) |
| --- | --- | --- | --- | --- | --- |
| Aether | 40.3, 46.2 | 17.7, 16.9 | 204,827, 205,481 | 9,341, 9,299 | 251.9 → 9.1, 301.0 → 39.3 |
| Nether | 62.4, 46.9 | 50.2, 19.4 | 204,884, 205,706 | 9,301, 9,309 | 278.9 → 56.2, 245.5 → 29.4 |

The read-lock count represents original area lookups, including recursive lookups. The off-CPU estimate subtracts thread CPU from acquisition wall time and includes scheduling and instrumentation overhead. Write-lock counts and per-stage CPU are in the cycle report. The cache holds the area identity and quart X/Z within one fill. The original climate sampler still evaluates Y-dependent values and biome selection.

## Dreamtinker scatter ore

The `scatterparity` fixture with `--with-mod dreamtinker --with-mod immersiveengineering` exercises the registered `dreamtinker:shadow_silver_ore` feature against seeded layouts of stone, tagged silver, and existing ore. Each arm includes 120 measured placements. All four arms produced the same 360 block writes in the same order, placement decisions, RNG draw counts and next RNG values.

Aggregate feature CPU fell from 642 to 529 ms in the pair with tracing disabled and from 299 to 229 ms in the pair with tracing enabled. The instrumented process-wide count, including startup and warm-up, fell from 2,990,613 original two-tag calls to 4,208 across the same 534 feature calls. The cache lives within one feature invocation and applies to the exact Dreamtinker two-tag rule.

## Full-pack Aether

All six dedicated runs used the pack export, seed 104729, and 48 cold Aether chunks beginning at (-8, 84). Spawn-ready covers Overworld startup. Cold stage CPU includes concurrent worker activity elsewhere on the server.

| Variant | World load to spawn-ready (s) | Cold FULL chunks/s | p95 chunk-ready (s) | Cold starts CPU (s) | Cold biome CPU (s) |
| --- | ---: | ---: | ---: | ---: | ---: |
| Aquifer A1 | 52.73 | 5.272 | 7.25 | 4.801 | 0.179 |
| Aquifer A2 | 58.60 | 4.550 | 8.59 | 3.006 | 0.105 |
| Add Bronze B1 | 63.14 | 4.973 | 7.78 | 3.629 | 0.117 |
| Add Bronze B2 | 50.30 | 1.686 | 25.07 | 4.868 | 0.278 |
| Add TerraBlender C1 | 63.81 | 4.925 | 7.79 | 3.228 | 0.142 |
| Add TerraBlender C2 | 232.24 | 0.777 | 55.98 | 6.579 | 0.370 |

The full-pack pairs showed lower Bronze Dungeon start stack counts in JFR, from 14 to 6 samples and 15 to 1, with slower cold wall time. TerraBlender's dedicated fixture measured a repeatable reduction in lock acquisitions and fill time. Its full-pack Aether timings varied widely, including the longer startup and cold window in C2.

The two identical aquifer controls differed in 545 of 3,305,472 saved block states. The Bronze comparisons differed by 2,404 and 1,833 states. The TerraBlender comparisons differed by 1,824 and 2,824 states. Roseroot foliage was among the largest differences. All five comparisons matched every saved biome palette, structure start, and fluid-tick list in the 48 chunks.

## Full-pack Nether

Both matched pairs used 48 cold Nether chunks beginning at (88, 88). The baseline includes the aquifer and Bronze Dungeon changes. The candidates add the TerraBlender region cache.

| Run | World load to spawn-ready (s) | Cold FULL chunks/s | p95 chunk-ready (s) | Cold biome CPU (s) |
| --- | ---: | ---: | ---: | ---: |
| Control A1 | 55.18 | 0.328 | 139.49 | 20.395 |
| Control A2 | 70.09 | 1.835 | 14.43 | 3.275 |
| Candidate B1 | 738.42 | 0.565 | 61.32 | 6.315 |
| Candidate B2 | 87.88 | 1.248 | 29.01 | 4.286 |

The first pair improved cold throughput and p95. The second pair moved in the opposite direction. Host CPU samples reached zero idle during the slower segment of the campaign. During B1's long Overworld startup, worker stacks showed Blueprint biome queries for concentric structure placement. CPU increased across multiple unrelated stages with the same measured startup task counts. The controlled Nether fixture isolated the region lookup improvement from this variation.

The two identical controls differed at 23,636 of 3,145,728 saved block positions. The candidate comparisons differed at 20,148 and 26,758 positions. Soulstone, ore and vegetation were among the largest differences. All three comparisons matched every saved biome palette, structure start, and fluid-tick list.

## Combined Overworld regression

The final run order was B1, A1, A2, B2. The immediate controls include the aquifer, Bronze Dungeon, and TerraBlender changes. The combined arms also include Dreamtinker's predicate cache. The stock controls come from the aquifer timing campaign with the same test jar, JVM flags, seed and 48 cold target coordinates.

| Variant | World load to spawn-ready (s) | Cold FULL chunks/s | p95 chunk-ready (s) | Cold features CPU (s) |
| --- | ---: | ---: | ---: | ---: |
| Stock 1.0.20 A1 | 81.11 | 0.544 | 69.95 | 4.209 |
| Stock 1.0.20 A2 | 71.38 | 0.302 | 136.42 | 4.371 |
| Immediate control A1 | 70.98 | 0.215 | 180.23 | 11.984 |
| Immediate control A2 | 65.32 | 0.594 | 68.84 | 6.326 |
| Combined B1 | 55.35 | 0.538 | 67.09 | 5.861 |
| Combined B2 | 56.78 | 0.339 | 130.98 | 5.376 |

Relative to the stock controls, the combined arms reduced cold noise CPU from 40.89 and 37.95 seconds to 24.38 and 26.62. Cold carving CPU fell from 9.51 and 8.76 seconds to 3.81 and 4.71. The combined Overworld brought spawn-ready forward in both pairs. Cold throughput varied across pairs.

Relative to the immediate controls, features CPU fell from 11.98 and 6.33 seconds to 5.86 and 5.38. Multiple unrelated stages also changed between runs, so the direct scatter fixture supplies the isolated Dreamtinker measurement.

The two immediate controls differed in 39,006 saved block states with identical biome palettes. The combined comparisons against those controls differed in 40,328 and 45,811 states and 25 biome palettes each. Comparisons against the original stock controls differed in 21,788 and 46,697 states and in zero and 25 biome palettes. All comparisons matched structure starts and fluid ticks across 48 chunks. The exact scoped fixtures cover aquifer heights and saved terrain before decoration, Bronze Dungeon pieces and RNG, TerraBlender biome sampling, and Dreamtinker ore writes and RNG.

## Tectonic dry-sky aquifer

The proof uses the Tectonic 3.0.17 fluid picker, the exact preliminary density samples around a chunk and the active Better Caves 2.0.7 liquid altitude. It preserves the original aquifer's fluid-update answer on demand. Use `-Dauram.worldgen.drySkyProbe=true` for counts and `-Dauram.worldgen.verifyDrySky=true` to compare every skipped result and flag to the original. Keep those flags off for timing.

At the pack's Y=1024 ceiling, seed 123456789 and 48 cold chunks per run, the two low-terrain comparisons used 16.12 and 14.06 seconds of noise CPU on the controls, and 10.19 and 6.48 seconds on the candidates. End-to-end throughput ranged from 1.03 to 3.28 chunks per second on the controls and from 0.83 to 5.47 on the candidates. In the mountains, noise CPU was 14.40 and 14.87 seconds on the controls and 15.89 and 12.19 on the candidates. Both mountain candidate runs had slower request-to-FULL timing.

The original aquifer agreed on 14,481,840 skipped states and fluid-update flags in a headless Forge replay. The pre-decoration saved comparison matched all 13,369,344 block states, biomes, fluid ticks, structure starts, heightmaps and effective light values over 48 chunks. Use the saved-chunk comparator's `--skylight` option for the Overworld so an implicit full-brightness layer and its explicit representation compare equally. Repeat completed-chunk controls had placement differences, including stone and decorations.

## Full-pack pre-decoration parity

Run `performance_smoke.py --mode pregenparity` with a full server template and seed 104729. The fixture requests three 12×12 Overworld grids through the normal chunk scheduler, serializes each chunk at `CARVERS`, and reads every saved chunk back. Compare the two `pregen-parity-world` directories with `compare_saved_chunks.py --before-decoration --require-identical --positions <control>/pregen-chunks.csv --output parity.json`.

Pass `--java-arg=-Dauram.smoke.orderBlueprintSlices=true` and `--java-arg=-Dauram.smoke.orderTerraBlenderRegions=true` to both parity arms. These smoke-only hooks hold the biome inputs constant across restarts: full-pack controls otherwise assigned different TerraBlender regions to the same region indices and generated different terrain before decoration. The ordered repeat control matched all 120,324,096 block states in 432 saved chunks, plus biomes, structure starts and references, fluid ticks, pending post-processing, heightmaps, and light data. Do not use these fixture flags to claim production throughput.

## Terrain sampler pooling

`terrainreuse` compares a fresh `TerrainCell` with a sampler moved between origins. The full-pack run matched 3,726,592 block states and their aquifer fluid-update flags, and 7,680 height and preliminary-surface lookups across 160 positions on three seeds. With only `reuseTerrainNoise` enabled, the `pregenparity` candidate matched all 432 control chunks before decoration. The short parity run tests output, not sustained FULL throughput.

## Chunk sampler pooling

With `reuseTerrainNoise` and `reuseChunkNoise` enabled, the full-pack fixture matched all 432 saved control chunks and repeated the same block-state fingerprint. Chunk samplers remain attached to one chunk through biome fill, terrain fill, surface, and carvers. Only exact vanilla noise generators with an empty blender borrow from the pool.

## Biome prefilter and parallel scheduling

The prefilter scans quart positions lazily and shares the results across structure candidates in the same chunk. The exact allowlist covers only generators whose start-biome test stays within the chunk. BWG Arch uses the chunk center. Nyctophobia Mushroom and Malum Weeping Well use projected jigsaw centers, which can leave the chunk and cannot use this prefilter.

Run `pregenparity` with `--java-arg=-Dauram.smoke.checkArchPrefilter=true` to exercise both paths for BWG Arch. It matched the unfiltered start position and rejected a disjoint biome predicate before terrain. The cumulative candidate matched 120,324,096 block states and all other saved data in the same 432 CARVERS chunks as the ordered control.

The `ws6-guard` build matched all 432 saved control chunks with `prefilterStructureBiomes` enabled. Adding `parallelWorldgen` also matched, as did both runs with the surface biome cache, cached chunk bounds, and direct layer scan enabled. All four compared 120,324,096 block states, biomes, starts, references, fluid ticks, post-processing, heightmaps, and light data under the two fixture ordering flags. These runs predate the resumable biome scan, aquifer and material rebuild, and router lookup changes. They do not establish parity for those changes or a sustained FULL throughput result.

Parallel scheduling preserves the chunk status dependencies. The center chunk's parent future finishes before a status starts, and structure references wait for the neighboring chunks' structure-start futures. Writes to a protochunk's starts and references stay on their respective chunk stages. Readers still see the original maps and reference order. `StructureManager` scopes its region and delegates to the chunk and `StructureCheck`; it keeps no mutable lookup map of its own. `StructureCheck` publishes loaded results and reference increments under a cache lock and leaves disk reads outside it. `StructureStart` protects its reference count, and vanilla already publishes the derived bounding box through a volatile field.

With all worldgen toggles enabled, a full-pack stress run on the M4 Max generated 40,668 new Overworld FULL chunks in 1,800.001 seconds: 22.593 chunks/s at 81.14% mailbox occupancy. The run used the same seed, 192 pending requests, no CPU limit, and no parity-only flags. It ended normally with no generation exception, `ConcurrentModificationException`, or observed deadlock. The log recorded one duplicate POI at `(866, 74, 882)` during warmup, also present in the fossil-only run at the same coordinates. ModernFix also logged that it suppressed a chicken mount event to avoid a deadlock. The stress fixture used AuramAdapt 3.0.0; it predates the merge that brings in AuramAdapt 3.0.1 support.

### Concurrency audit

Checked the installed Forge classes and mixin targets against C2ME's 1.20.1 threading-worldgen fixes (`9519f81`). Auram leaves features and structure placement on the original queue. It does not parallelize the writes to piece-local decoration flags, mineshaft entrances, or placement data covered by several C2ME patches. The added worker lanes only run on the Overworld's exact `NoiseBasedChunkGenerator`. The chunk priority sorter queues each task with its original holder ticket.

| Paths audited | Treatment |
| --- | --- |
| Vanilla stronghold, fortress and end city; Lithostitched; Witchery; Integrated API | One monitor guards shared vanilla piece selectors and unaudited generation and placement callbacks. Lithostitched redirects even vanilla jigsaw starts and can delegate to other structures; a lock per namespace would not protect that path. The exact allowlist bypasses the monitor for audited generators only. |
| YUNG's API and installed structure mods, Mowzie's Mobs, Ice and Fire, Malum, BWG, Embers, Nyctophobia, Ars Nouveau, Thaumaturge | Their modded generators use the same monitor unless explicitly audited for concurrent execution. Structure templates use a separate palette-cache guard; it is also active on the serial paths that share the templates. |
| Blueprint, TerraBlender, Puffish, Tectonic, Environmental, BWG, Nature's Spirit | Blueprint structure repaletting stays on the decoration queue; TerraBlender and Puffish use the same biome lookups as before. Environmental and BWG store mutable scratch on the surface system, so each worker gets its own instance from the same inputs. Tectonic's carving hook reads the per-call context and configuration. |
| Better Caves | The controller monitor covers lazy installation and its mutable processed-chunk set. Chunk-local carving state stays with the owning chunk; pooled aquifers restore the Better Caves liquid-region association. |
| BioMeSpy and ModernFix | BioMeSpy clears the possibility cache at `checkStart` entry. ModernFix can reject an impossible position after disk lookup. The concurrent outer map allows the clear. Auram only takes over the vanilla fallback after both mod hooks have had a chance to run. |

### Local optimization oracles

The cumulative `ws6-composed-checks` jar matched the ordered control across 120,324,096 block states in 432 saved CARVERS chunks. Biomes, structure starts and references, fluid ticks, post-processing, heights, and light data also matched. The layer-placement oracle matched 106,827 returned positions and the next RNG state across 256 cases. The full-pack `surfacejitter` fixture verified raw biome corners, cache isolation across workers, and a generated FULL chunk. These are scoped checks, not a stress-test result.

With the pack loaded, `terrainreuse` and `-Dauram.smoke.checkRouterInterning=true` matched 3,726,592 block states and fluid flags, 7,680 heights, and 7,680 preliminary surfaces across three seeds. The fixture reused the sampler from a distant origin in all 480 cases and observed 614,736 wired-router source entries across the `RandomState` instances. This compares reused and interned samplers to fresh samplers with interning disabled.

## 1.0.291 release validation

The reobfuscated 1.0.291 runtime jar passed 222 tests against AuramAdapt 3.0.1. The hidden Prism client joined a fresh singleplayer world with the live pack's 558 mod jars. The scripted reopen did not finish. After shutting down the disposable client, all 49 inspected Overworld chunks around spawn were saved at `minecraft:full`. The client log had pack data errors for tags and advancements but no chunk generation exception or concurrent modification error.

The dedicated server fixture with AuramAdapt 3.0.1 passed the layer and Arch-start checks. Its 432 saved CARVERS chunks matched the ordered control across 120,324,096 block states, biomes, structure starts and references, fluid ticks, pending post-processing, heightmaps, and light data.

The first full-pack run of the reobfuscated 1.0.291 candidate generated 4,529 new Overworld FULL chunks in 300.050 seconds: 15.094 chunks/s at 75.21% mailbox occupancy. It used seed 104729, 192 pending Chunky requests, all worldgen toggles enabled, and all 16 processors visible to Java. The live Prism client was open during this measurement. The result misses the 20 chunks/s target; it does not establish that the client caused the shortfall.

Structure-biome scans accounted for 39,211 of 66,094 worker samples (59.33%) in this window. Perlin sampling accounted for 34,825 of those scan samples. The earlier 20.577 chunks/s run had the same main hotspot (59.44% of worker samples), so the slow run did not expose a new dominant call path.

The same jar and settings, with the Prism client closed, generated 5,997 new Overworld FULL chunks in 300.003 seconds: 19.990 chunks/s at 80.44% mailbox occupancy. This repeat is also below target without rounding. Structure-biome scans accounted for 36,784 of 67,240 worker samples (54.71%). No chunk generation exception or concurrent modification error appeared in either benchmark log.

The exact same runtime jar and AuramAdapt 3.0.1 sustained **24.151 FULL chunks/s** across 1,800.048 seconds in the stress run: 43,473 new Overworld FULL chunks at **78.56% mailbox occupancy**. All 16 processors were available, the request cap remained 192, and all worldgen toggles stayed on. The server saved and exited normally. No generation exception, concurrent modification error, or deadlock was observed. ModernFix reported skipping one chicken mount event to avoid a deadlock. Structure-biome scans remained the largest profiled cost at 54.09% of worker samples. The measured 30-minute rate clears the target without workstream 7, but the shorter windows show that the rate is not constant across the run.

The singleplayer log is not error-free. Archived 1.0.287 world joins already report matching pack diagnostics, including the Rubinated Nether and Colossal Chests advancement errors and the Apotheosis loot-rule errors. The 1.0.291 client joined its fresh world and saved FULL chunks without a generation exception; the automated reopen remains unverified.
