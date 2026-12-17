# Adapt mixin migration

AuramCore patches Adapt with 60 mixins that target `art.arcane.adapt.*`. Most of them break whenever Adapt
changes internals. This migration moves each patch into AuramAdapt (`AuramMods/AuramAdapt`) as either an
upstreamable fix, a setting, or a small API hook, and makes AuramCore call that API instead.

## Rules

- **Upstream-friendly AuramAdapt diffs.** New API types go in new files under `api/` (server) or
  `AdaptClientApi` (client), marked `@ApiStatus.Experimental`. Edits to existing Adapt classes are limited to
  a short call at the decision point (`if (Hooks.x(...)) ...`). Don't reformat or reorganise Adapt code.
  Genuine bugs are fixed the way upstream would fix them.
- **Register, don't patch.** AuramCore registers providers through the public API from its Adapt
  integration entry point. It never reaches into `art.arcane.adapt.engine`, `client`, `mod` or `content`
  internals for something the API covers.
- **Platform-neutral API.** Server hooks use `PlayerRef`, `Id` and `PlayerProfile`, not Forge types.
  Forge-only behaviour lives in `adapters/mod-common`.
- **No Auram defaults in Adapt.** With no AuramCore present, AuramAdapt behaves like upstream unless the
  change is a bug fix.
- **Remaining mixins are listed and justified** in the "Kept" table below.

## Build and verify

- AuramAdapt: `JAVA_HOME=$(/usr/libexec/java_home -v 25) ./gradlew -p adapters/forge -PminecraftVersion=1.20.1 build`
  (runs the full test suite, 1,385 tests at 3.0.0). The jar lands in `adapters/forge/build/1.20.1/libs/`.
- AuramCore normally compiles against a pinned Adapt jar from the pack repo (`build.gradle`, `auram.pack:Adapt-*`).
  Until an AuramAdapt release with these hooks is pinned there, build with
  `-PauramAdaptJar=<path to the AuramAdapt jar>`, which replaces the compile, test and hook-check jars.
  Gradle 8.8 needs JDK 21: `JAVA_HOME=$(/usr/libexec/java_home -v 21.0.9) ./gradlew build -x deployToModpack -PauramAdaptJar=...`.
  Excluding `deployToModpack` avoids copying a second AuramCore jar into Prism.
- The AuramAdapt build needs `VolmLib` and `Wormholes` checkouts beside the repo (or `-PlocalVolmLibDirectory`,
  `-PlocalWormholesDirectory`).
- `AdaptHookCheckTest` checks every remaining Adapt hook against that same AuramAdapt jar and compares the
  compiled Adapt targets with the Kept table.
- Boot check: install both jars in the Auram Prism instance, reach the title screen with no crash report and
  no `Mixin apply failed`, and confirm `Adapt core started with 79 skill(s)` once a world loads.

## Status

Legend: ☐ to do · ◐ in progress · ☑ done (AuramAdapt hook on the feature branch, AuramCore mixin deleted, both
builds and test suites pass). The boot check runs once all groups are done.

### A. Player suspension (zero dimension)
AuramAdapt: `AdaptPolicies.suspension(PlayerSuspension)` (`api/policy`). A suspended player is skipped in
`AdaptPlayer.onTick` and `XP.award`, gets an empty receipt from `PlayerSkillLine.award`, and has no usable
adaptations (`AdaptationRuntimeGuards.canUse`, `canEvaluateActiveLevel`). AuramCore:
`AdaptPolicies.suspension(ZeroAdapt::suspended)`.

Design change from the plan: policies live in `AdaptPolicies` rather than `AdaptApi.players()`, so a policy
needs no host key and survives core restarts, like ability hooks.

| Mixin | Status |
|---|---|
| `origin/ZeroAdaptTickMixin` | ☑ |
| `origin/ZeroAdaptXpMixin` | ☑ |
| `origin/ZeroAdaptAbilityMixin` | ☑ |
| `skillassign/AdaptSkillUnlockXpMixin` (suspended receipt) | ☑ |

### B. Skill assignment
AuramAdapt: `AdaptPolicies.skillAccess(SkillAccess)` with `canUse`, `canEarn`, `credits` and `alwaysListed`,
plus `SimpleSkill.omitMutationKit()`. Every policy must allow; operators and debug mode don't bypass one.

- `canUse` is checked in `SkillRuntimeGuards.hasUsePermission` and `AdaptationRuntimeGuards.hasUsePermission`.
- `canEarn` only widens access: `AdaptationGate.shouldSkipPlayer` lets gameplay XP through when the player can
  use the skill **or** a policy says they can earn it (`SkillHost.canEarn`, which still checks Adapt's
  permission node). `XP.award` keeps upstream's gate call. This replaces the re-entrant
  `checkingXpPermission` workaround.
- `credits` runs after `SkillXpEvent` listeners in `PlayerSkillLine.award`. Returning false withholds the XP,
  and AuramCore uses it to unlock a skill on its first credited XP. Every policy is asked.
- `alwaysListed` lists a skill on the skills page before progress (`SkillsGui.entries`).

AuramCore: `AuramSkills.installAccess()` registers one policy; `ManagedSkill` calls `omitMutationKit()`.

| Mixin | Status |
|---|---|
| `skillassign/AdaptSkillAccessMixin` | ☑ |
| `skillassign/AdaptAbilitySkillAccessMixin` | ☑ |
| `skillassign/AdaptGameplayXpAccessMixin` | ☑ |
| `skillassign/AdaptSkillUnlockXpMixin` (unlock on first credited XP) | ☑ |
| `skillassign/AdaptAssignedSkillsGuiMixin` | ☑ |
| `skillassign/AdaptSkillKitMixin` | ☑ |

### C. XP curve
AuramAdapt: `XpCurves.register(String, XpCurve)` (`api/xp`) and an `addonXpCurve` setting that names the
registered curve to use instead of `xpCurve`. Blank, or a name nobody registered, keeps `xpCurve`. `XP.curve()`
resolves it, and the level caches key on the resolved curve. `XpCurve.levelForXp` gets the level cap, so a
curve needs no Adapt config access. AuramCore: `AuramXpCurve.install()` registers `auram`.

Bug fix: a curve that resolves whole levels (`SKYRIM`, `WOW`, or an addon curve) always reported 0 progress
through the level. `XP.getLevelProgress` now measures it from the XP of this level and the next, for
`PlayerSkillLine.getLevelProgress` and the XP ticker (`Notifier.sendXpEarned`).

Design change from the plan: a separate `addonXpCurve` setting instead of letting `xpCurve` accept ids, since
`xpCurve` is an enum field that Adapt's config parser can't extend without the old Gson codec mixin.
**Pack config change:** `config/adapt/adapt.toml` needs `addonXpCurve = "auram"`. The old
`xpCurve = "AURAM"` now reads as the default curve.

The Bukkit `AdaptPlaceholders` edit (it uses `XP.curve()`) could not be compiled here, because the Bukkit
module can't resolve `HiddenOre:master-SNAPSHOT`. That problem predates this change.

| Mixin | Status |
|---|---|
| `adapt/AdaptXpCurveMixin` | ☑ |
| `adapt/AdaptXpCurveCodecMixin` | ☑ |
| `adapt/AdaptXpProgressMixin` | ☑ |
| `adapt/AdaptXpTickerProgressMixin` | ☑ |

### D. Bug fixes in AuramAdapt (nothing replaces them in AuramCore)

| Mixin | Fix | Status |
|---|---|---|
| `adapt/AdaptFoodSaturationMixin` | `PlayerHooks.feeding` returns vanilla's nutrition when no handler changed the clamped food level (`FoodRules`, tested) | ☑ |
| `skillassign/AdaptRealPlayerBindingMixin` | `ModPlayerRef.rebind` never replaces a real player with a fake one sharing its UUID (all three variants) | ☑ |
| `adapt/AdaptConfigWatchRootsMixin` | None needed: AuramAdapt already passes only the three sibling roots, so the mixin filtered nothing | ☑ |
| `adapt/AdaptWorldPlayerDataMixin` | None needed: Adapt 3.0 already stores per world (`<world>/adapt`, SQLite). AuramCore's `AdaptLegacyPlayerData` moves profiles from the old `<world>/data/adapt/players` before Adapt's store conversion | ☑ |
| `adapt/AdaptAbilityBadgeMixin` | Already inert: its colour constant no longer exists in AuramAdapt 3.0.0 (the soft hook was skipped at runtime) | ☑ |

### E. One-off server hooks

| Mixin | AuramAdapt | Status |
|---|---|---|
| `questadapt/AdaptPowerCapacityMixin` | `AdaptPolicies.powerBonus(PlayerSection<T>, ToIntFunction<T>)`, added in `PlayerData.getMaxPower` | ☑ |
| `adapt/AdaptLanguageHotloadMixin` | `applyLanguageUpdatesLive` setting (default true) | ☑ |
| `felling/AdaptAxesCuttingToolMixin` | `BlockBreakEvent(..., ItemRef tool)` and `tool()`; `SkillAxes` checks `e.tool()` | ☑ |
| `felling/AdaptBlockSnapshotMixin` | `ModRefs.brokenBlock(level, pos, priorState)`, a `ModBlockRef` that reports the state it broke from | ☑ |

Design changes from the plan:

- The power bonus reads from the addon's own player section, because Auram's quest power is stored there.
  This needs no `PlayerProfile` for offline data. `AdaptQuestProgress` replaces its registration whenever
  the content registers again.
- Language: one setting instead of two. With `applyLanguageUpdatesLive = false`, downloaded updates and
  newly installed locales are still written to `languages/`, and they apply on `/adapt reload` or a restart.
  **Pack config change:** `config/adapt/adapt.toml` needs `applyLanguageUpdatesLive = false` to keep Auram's
  old behaviour.
- Felling: Auram still builds the felled-block event itself, because only AuramCore knows about the other
  mod's tree feller. Adapt now supplies the tool and the pre-break block state, so no Adapt internals are
  patched.

### F. Discovery and Insight
AuramCore sets `AdaptClientApi.insightFocusTiming(new InsightFocusTiming(65, 155))`. Without this override,
Adapt uses 140 ms in both directions. The preference panel now reads the minimum ranks already carried on
each toggle choice and hides controls with no reachable choice. No new preference property or wire field is needed.

| Mixin | AuramAdapt | Status |
|---|---|---|
| `adapt/InsightHudMixin` | See Kept | Kept |
| `adapt/InsightFocusMixin` | `AdaptClientApi.insightFocusTiming(InsightFocusTiming)` | ☑ |
| `adapt/DiscoveryInsightMixin` | See Kept | Kept |
| `adapt/AdaptOverlayControlsMixin` | Use existing minimum levels for binary choices | ☑ |

### G. Knowledge on the HUD and held notifications
AuramAdapt posts `KnowledgeGrantedEvent` after a positive grant is credited. AuramCore keeps its existing Forge
packet so unmodified Adapt clients and servers don't need a new wire capability. The client forwards the packet to
`AdaptClientApi.hud().showKnowledge(...)`. Adapt measures and draws the label for both activity and pinned rows.
`holdNotificationsWhile(BooleanSupplier)` defers XP, knowledge and level-up visuals without deferring skill state.
The tracker tint moved to `AdaptTrackerTintMixin` for Group H review; it no longer handles knowledge.

| Mixin | Status |
|---|---|
| `adapt/AdaptKnowledgeGrantMixin` | ☑ |
| `adapt/AdaptKnowledgeRowMixin` | ☑ |
| `adapt/AdaptSkillTrackerMixin` | ☑ (tint remains in Group H) |
| `adapt/AdaptXpNotificationsMixin` | ☑ |

### H. Dark theme
AuramCore registers `AdaptClientApi.appearance(UiAppearance)` to select flat kit chrome and map text ARGB.
`AdaptClientApi.rendering()` identifies the HUD, HUD editor, and kit draw for Dark Mode Everywhere. It also
covers Auram's offscreen book preview. The API defaults to stock chrome and text. `PageTone.DARK` uses
Adapt's own palette and textures, so switching tones would not preserve the pack's skill-tinted pages or toasts.

| Mixin | Status |
|---|---|
| `adapt/AdaptUiThemeMixin` | Kept |
| `adapt/AdaptUiRampMixin` | Kept |
| `adapt/AdaptThemeKitMixin` | Kept |
| `adapt/AdaptChromeMixin` | ☑ |
| `adapt/AdaptTomeMixin` | ☑ |
| `adapt/AdaptTextColorsMixin` | ☑ |
| `adapt/AdaptTooltipPaletteMixin` | Kept |
| `adapt/AdaptProgressColorsMixin` | Kept |
| `adapt/AdaptHudPaintMixin` | Kept |
| `adapt/AdaptSkillAccentMixin` | Kept |
| `adapt/AdaptToastLookMixin` | Kept |
| `adapt/AdaptToastWidgetMixin` | Kept |
| `adapt/AdaptTrackerTintMixin` | Kept |
| `adapt/AdaptHudRendererMixin` | ☑ |
| `adapt/AdaptHudColorsMixin` | ☑ |
| `adapt/AdaptOverviewSearchMixin` | Kept |
| `adapt/AdaptThemedBookMixin` (paper tint) | Kept |
| `adapt/AdaptOverviewKitMixin` (dark rendering wrapper) | ☑ (overview controls remain in I) |

### I. Full-bleed book layout
AuramCore sets `AdaptClientApi.bookBodyTextScale(0.8)` for skill and adaptation descriptions, level text,
and XP guide paragraphs. Adapt marks these roles where it creates or renders them. It uses the same scale
for layout and drawing, and leaves unrelated text and the stock `1.0` scale alone.

The proposed viewport, transition, layout and reveal APIs would have to expose the mutable widget tree,
private book geometry or Forge's framebuffer. Keep those local patches instead of treating the whole layout
as an Adapt API. Reveal filtering is paired with the pack's page layout and card density and remains there.

| Mixin | Status |
|---|---|
| `adapt/AdaptBookLayoutMixin` | Kept |
| `adapt/AdaptBookClipMixin` | Kept |
| `adapt/AdaptBookBandMixin` | Kept |
| `adapt/AdaptBookDressingMixin` | Kept |
| `adapt/AdaptThemedBookMixin` (particles, wisps, flyers) | Kept |
| `adapt/AdaptOverviewPopoverMixin` | Kept |
| `adapt/AdaptBookScreenMixin` | Kept |
| `adapt/AdaptScreenMixin` | Kept |
| `adapt/AdaptOverviewKitMixin` (overview controls) | Kept |
| `adapt/AdaptScreenAccess` | Kept |
| `adapt/AdaptSkillsAccess` | Kept |
| `adapt/AdaptSkillProgressionMixin` | Kept |
| `adapt/AdaptBookDescriptionMixin` | ☑ |
| `adapt/AdaptSkillGuideTextMixin` | ☑ |
| `adapt/AdaptLevelTextMixin` | ☑ |

### Kept

Mixins that still exist after the migration, with the reason each can't be an API call.

| Mixin | Target | Reason |
|---|---|---|
| `adapt/ChronosCancellation` | `AiHooks` | The navigation census reads the final `pathfinding` return value to distinguish cancellation from other null paths. An event listener can run before later listeners change the decision. The hook never changes the result. |
| `adapt/InsightHudMixin` | `InsightHud` | Uses Minecraft's picked entity, draws Auram's world-space entity bars, and swaps in a local readout when the Auram focus channel is negotiated. A target callback alone cannot replace the render and state changes. |
| `adapt/DiscoveryInsightMixin` | `DiscoveryInsight` | Pairs with the Auram focus channel to resolve a Forge entity, check server line of sight before XP credit, and redact target details by rank. Replacing it needs a coordinated targeting and trust model for both sides, not a server hook that exposes native entity handles. |
| `adapt/AdaptUiThemeMixin` | `UiTheme` | Replaces the light-tone token set and changes how skill accents tint the panel. Publishing a palette shaped like `UiTheme` would tie the API to its 29-field widget record. |
| `adapt/AdaptUiRampMixin` | `UiRamp` | Replaces the fallback page, ink, and leather ramps shared by widget painters. Its fixed array indices are private art recipe inputs, not semantic palette roles. |
| `adapt/AdaptThemeKitMixin` | `ThemeKit` | Recolors the page wash from the owner's skill color. Exposing the raw `'4'` and `'p'` sprite roles would make the kit's art encoding part of the API. |
| `adapt/AdaptTooltipPaletteMixin` | `KitScreen` | Temporarily replaces inline legacy colors for tooltip text, then restores the page's palette. The plain ARGB text hook cannot change these in-band colors without also recoloring the rest of the page. |
| `adapt/AdaptProgressColorsMixin` | `ProgressBar` | Sets the framed track and border and computes the fill against that track. A callback for `UiTheme` tokens alone cannot represent these distinct paint layers and their contrast rules. |
| `adapt/AdaptHudPaintMixin` | `HudPaint` | Replaces HUD-specific slips, ink, skill accents and tracks; those painters use separate color rules from the book. Keeping it avoids exposing low-level draw roles as public API. |
| `adapt/AdaptSkillAccentMixin` | `Palette` | Uses Auram's accent contrast against its custom page wash. This would belong with a semantic book palette rather than globally remapping skill colors used by other renderers. |
| `adapt/AdaptToastLookMixin` | `ToastLook` | Sets several cached paint fields together for a toast's lead and partner hues. The cache and mutable look fields are private renderer details. |
| `adapt/AdaptToastWidgetMixin` | `ToastWidget` | Resolves lead/partner skill colors from the HUD frame for the toast look and adjusts independent flash and divider layers. A single text or paper-color override would miss these. |
| `adapt/AdaptTrackerTintMixin` | `SkillTrackerWidget` | Tints both XP and pinned row backgrounds from the live skill catalog and the row's highlight. The shared HUD paper palette has neither the skill nor the highlight. |
| `adapt/AdaptOverviewSearchMixin` | `TextField` | Applies overview-specific placeholder ink only while Auram redraws the native search control. A global placeholder override would affect unrelated forms. |
| `adapt/AdaptThemedBookMixin` | `ThemedBook` | Tints each sheet by its owning skill and relocates three types of decoration for the full-bleed viewport. The sheet and decoration calls share private book geometry. |
| `adapt/AdaptBookLayoutMixin` | `AdaptScreen` | Changes bounds in both solve and placement, keeps the snackbar inside the plate, and builds edge decorations for those bounds. A viewport rectangle alone would leave Adapt's size cap and reserved feedback area in place. |
| `adapt/AdaptBookClipMixin` | `KitScreen` | Overrides the opening offset and clips the live book but not Auram's offscreen capture. These are paired with Auram's own opening animation and capture coordinates. |
| `adapt/AdaptBookBandMixin` | `BandStage` | Lets band art cross the plate edge in the full-bleed book without dropping protected regions. The numeric insets are specific to the band fitter. |
| `adapt/AdaptBookDressingMixin` | `Dressing` | Lets page art cross the new plate edges while still respecting protected boxes. A viewport hook would not change the dresser's fit checks. |
| `adapt/AdaptOverviewPopoverMixin` | `Popover` | Positions and sizes the native popup below Auram's top bar only in the overview. The active viewport depends on Auram's own UI state. |
| `adapt/AdaptBookScreenMixin` | `MinecraftUiScreen` | Uses native `GuiGraphics` and two mouse-input modes while Auram captures and composites the opening frame. This is specific to Auram's Forge screen transition. |
| `adapt/AdaptScreenMixin` | `AdaptScreen` | Replaces the overview control placement with Auram's live skill tree layout. A general placement hook would have to expose mutable native controls. |
| `adapt/AdaptOverviewKitMixin` | `KitScreen` | Draws the native controls into Auram's in-world overview, while retaining the original UI's input and tooltip state. It no longer handles dark render tracking. |
| `adapt/AdaptScreenAccess` | `AdaptScreen` | Opens a skill through Adapt's internal router from Auram's external tree. Publishing that router would also expose navigation and screen ownership internals. |
| `adapt/AdaptSkillsAccess` | `SkillsScreen` | Reuses the exact native list after overview search and visibility filtering. Returning that private list as a public view would expose UI state beyond the catalog. |
| `adapt/AdaptSkillProgressionMixin` | `SkillScreen` | Applies Auram's reveal rules as Adapt rebuilds visible groups and opts into a fourth card only on the wide page. A general catalog filter would also affect other catalog consumers. |

Related patches with non-Adapt targets: `darkmodeeverywhere/AdaptOverviewContrastMixin` reads the draw scope
from Dark Mode Everywhere; `menu/AdaptBookScissorMixin` transforms vanilla `GuiGraphics` scissors during
Auram's offscreen book capture. Neither targets `art.arcane.adapt.*`.

## Log

Record each landed step here: date, AuramAdapt commit, AuramCore commit, what was verified.

- 2026-12-03 · Group D (AuramAdapt d50b046d1, AuramCore 64c3828) · Both builds and test suites pass. Removed 5 mixins (food saturation, fake-player
  rebind, config watch roots, world player data, inert ability badge). Added `AdaptLegacyPlayerData`.
  Fixed `InsightVisibilityTest` for AuramAdapt's `AdaptationView.usage`.
- 2026-12-03 · Groups A and B (AuramAdapt 8c6c690c9) · AuramAdapt api, core, content and Forge tests pass, as do AuramCore's build
  and tests. Removed 9 mixins (3 zero-dimension, 6 skill assignment) and AuramSkills' re-entrant XP
  permission check.
- 2026-12-03 · Group C (AuramAdapt 922c1bb24) · AuramAdapt api and core tests (new `XpCurvesTest`,
  `AddonXpCurveTest`) and the Forge build pass, as do AuramCore's build and tests (new `AuramXpCurveTest`).
  Removed 4 mixins and `AdaptXpProgress`. Needs `addonXpCurve = "auram"` in the pack's `adapt.toml`.
- 2026-12-03 · Group E (AuramAdapt 8de7aaade) · The Forge build and AuramCore build and tests passed,
  including `packAdaptHookTest`. Removed 4 mixins for quest power, language reload, and felling.
  Needs `applyLanguageUpdatesLive = false` to preserve the pack's language update behaviour.
- 2026-12-03 · Group G (AuramAdapt 5939cea6a) · The Forge and AuramCore builds, hook check, and targeted
  `PlayerProfileTest` passed. Removed four mixins; retained the tracker tint separately for Group H.
- 2026-12-03 · Group F (AuramAdapt 5e1615a71) · The Forge and AuramCore builds and tests passed,
  including the hook check. Removed two mixins and kept the paired Insight focus channel patches.
- 2026-12-03 · Group H (AuramAdapt 1c61c2210) · The Forge and AuramCore builds and tests passed,
  including the steady-state HUD allocation test and hook check. Removed five mixins and the dark-rendering
  portion of the overview wrapper.
- 2026-12-03 · Group I (AuramAdapt d0cb0070d, AuramCore a7def49) · The Forge build passed with 1,395 tests. AuramCore's
  build and all 213 main tests passed, including the check that the 25 Adapt-targeting mixins match Kept.
  Removed three body-text mixins and their helper. Kept the layout and rendering patches that need native
  UI internals.
- 2026-12-03 · Prism smoke test (Minecraft 1.20.1, Forge 47.4.10) · With both built jars installed, the
  pack reached the title screen and loaded a copy of a single-player save. Adapt registered 79 skills and
  the player joined. Neither launch logged `Mixin apply failed` or produced a new crash report.
