# Origins API

`auram:zero` gives a player an origin on their first join to a world, including when they create a new singleplayer world. A player who leaves during selection resumes it on their next join. Existing player saves keep their current progression. The origin selection is saved separately from the current origin definition, so changing a definition does not change anyone’s selection.

On a dedicated server, the selected ID is stored in `<world>/playerdata/<uuid>.dat` at `ForgeData.PlayerPersisted["auram:origin"].Id`. The integrated singleplayer host also saves this profile in `level.dat` under `Data.Player`. Deleting only region files leaves the player's origin intact.

Dedicated servers find the available origins' safe landing points at world startup and generate a five-chunk radius around each one. The selector shows how many origins are prepared, then offers the finished landings. Completed locations are saved with the world. Preparation retries unfinished origins on a later world startup. Singleplayer shows the choices immediately and prepares the selected landing on demand.

Register an `OriginDefinition` from common mod setup before players connect. Use a stable resource ID and a translatable label. The icon should be a 32 × 32 GUI texture. The RGB color controls the card border, glow, and detail dialog. Add a translation for the label key with `.description` appended for the dialog description. A landscape PNG at `assets/<namespace>/textures/gui/origins/<origin path>_art.png` fills the dialog. Use a 3:2 image and keep detail along the lower edge subdued for the title and controls. Origins without artwork use their icon and theme color.

```java
var data = new CompoundTag();
data.putString("quest_theme", "kitchen_sink");
OriginApi.define(new OriginDefinition(
        new ResourceLocation("example", "workshop"),
        "gui.example.origin.workshop",
        new ResourceLocation("example", "textures/gui/origins/workshop.png"),
        0x82d4bc,
        List.of(new ItemStack(Items.STONE_PICKAXE)),
        Map.of(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET)),
        List.of(new ItemStack(guideItem)),
        20.0,
        data));
```

The starter inventory combines the shared template and the origin’s own `items`, in that order. The default shared template contains 16 bread, and Kitchen Sink adds one stone axe. Use `OriginApi.setGlobalStarterItems(List.of(...))` during common setup to replace the shared template, or pass `false` as the last `OriginDefinition` argument to skip the template for one origin. `OriginApi.starterItems(origin)` returns the combined inventory as fresh stacks. Players receive the kit when they finish selecting an origin.

Equipment goes into the specified slots. Inventory grants put tools and food in the hotbar first, auto-equip armor and compatible Curios in free slots, and send other items to the main inventory. Add specialty tools to the `auram:starter_tools` item tag to include them in the hotbar. Starter books enter the same persistent Books library as other readable guides and use the same supported book formats. Starting max health sets the base health attribute once, at selection. `extraData()` supplies origin-wide configuration, while `playerData()` is stored per player. Both return copies.

- `OriginApi.currentOrigin(player)` returns the saved ID, if the player has selected one.
- `OriginApi.currentDefinition(player)` returns the current definition for that ID, if it is registered.
- `OriginApi.updatePlayerData(serverPlayer, tag -> tag.putBoolean("example:quest_started", true))` stores quest-specific data on the server thread.
- Subscribe to `OriginSelectedEvent` on the Forge event bus to act once after the player reaches the origin’s destination and receives the starting kit. Its `player()` and `origin()` methods expose the player and the applied definition.

## Kitchen Sink

Kitchen Sink stays selectable even if the server could not prepare a landing. It starts on safe ground near the Overworld spawn when available, or at the world spawn itself, without searching for a structure. It adds a stone axe to the shared kit and has unrestricted realm travel from selection.

## Dune

Dune sends the player directly from Zero to the deck of a cargo airship in Atum. The ship is placed once per world with its crew, loot chests, and lower-deck workshop. Its deck is also the Dune death respawn point, with safe ground nearby as a fallback. Dune inherits the shared inventory and adds slimeballs, super glue, andesite alloy, and a waystone. It grants guides and starts the discovery quests and skill lines for Create, Tinkers’ Construct, Immersive Engineering, Satiscraftory, and Tom’s Simple Storage.

## Hell

Hell sends players from Zero to dry, walkable ground in the Nether’s Infernal Holt. The starter inventory uses the shared template. The origin adds the guides and discovery quests for Blood Magic, Embers, Arcane Archives, Terramity, and Hexerei. Nether arrival unlocks Hellscape through the usual dimension progression.

## Arcane

Arcane starts on solid ground near Twilight Forest’s world spawn. The Books library receives the Thaumonomicon, Botania’s Lexica Botania, and the Forbidden & Arcanus Field Guide. Thaumaturge records the crystal discovery, Strange Dreams, and obtaining the Thaumonomicon so First Steps is ready. Arcane uses the shared starter inventory.

## Umbral

Umbral starts on walkable ground in the Midnight’s Towering Vigilant Forest. It adds a Dark Matter Pickaxe and 36 glowstone dust to the shared kit. It grants Books guides and Journal discovery for ProjectE, Malum, Witchery, Bewitchment, Occultism, Applied Energistics 2, and Ender IO. Death returns the player to their Midnight landing site or safe ground nearby.

## Cloud

Cloud starts on walkable ground in the Aether with the shared inventory and a stone axe. It grants Books guides and Journal discovery for Apotheosis, Ars Magica Legacy, Ars Nouveau, Astral Sorcery, Mekanism, Refined Storage, and Extreme Reactors. Falling into the Aether void kills Cloud players, who respawn in the Aether.

## Aristocrat

Aristocrat begins at a Trek wooden manor in the Overworld. The first spawn prefers a sheltered room with a walkable floor. The starter kit adds Books guides and Journal discovery for Imperium, Apotheosis, and Tom’s Simple Storage. The player stays in Adventure mode and returns to the Overworld on death.

## Death respawns

Players respawn in their origin’s world. Kitchen Sink uses the Overworld, Hell uses the Nether, and Arcane uses Twilight Forest. A valid bed or respawn anchor in the starter world can replace the original position. Dune returns to its airship in Atum.

## Resetting a player

`/origin reset <player>` is available to operators and singleplayer hosts with commands enabled. It sends a confirmation to the connected target. The target can cancel, or hold the reset button for 2.5 seconds. The `--force` suffix starts the reset immediately.

The reset moves the player to Zero and clears their vanilla inventory, ender chest, progression, persistent Forge data, default-backed capabilities, Adapt profile, archived books, and the supported mod integrations. It keeps the player's UUID. Players in a shared FTB party leave before their personal quest data is cleared. If the player owns a shared party, ownership passes to the highest-ranked remaining member with UUID used to break ties. A one-player party keeps its identity and claims.

Subscribe to `OriginPlayerResetEvent` to clear external progression keyed to the player. This event runs on the server thread in Zero. Make the handler idempotent and limit it to the target’s records. Progress stored in a mod’s separate database needs an integration if a fresh Forge capability does not cover it.

An interrupted reset returns the player to the origin selector, including after reconnecting. The player can choose a new origin even if some prior progress remains.
