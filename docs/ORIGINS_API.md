# Origins API

`auram:zero` gives a player an origin on their first join to a world, including when they create a new singleplayer world. A player who leaves during selection resumes it on their next join. Existing player saves keep their current progression. The origin selection is saved separately from the current origin definition, so changing a definition does not change anyone’s selection.

Register an `OriginDefinition` from common mod setup before players connect. Use a stable resource ID and a translatable label. The icon should be a 32 × 32 GUI texture. The RGB color controls the card border, glow, and detail dialog. Add a translation for the label key with `.description` appended for the dialog description. A landscape PNG at `assets/<namespace>/textures/gui/origins/<origin path>_art.png` fills the dialog. Use a 3:2 image and keep detail along the lower edge subdued for the title and controls. Origins without artwork use their icon and theme color.

```java
var data = new CompoundTag();
data.putString("quest_theme", "kitchen_sink");
OriginApi.define(new OriginDefinition(
        new ResourceLocation("example", "workshop"),
        "gui.example.origin.workshop",
        new ResourceLocation("example", "textures/gui/origins/workshop.png"),
        0x82d4bc,
        List.of(new ItemStack(Items.BREAD, 4)),
        Map.of(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET)),
        List.of(new ItemStack(guideItem)),
        20.0,
        data));
```

Starter items go into the player’s inventory. Equipment goes into the specified slots. Starter books enter the same persistent Books library as other readable guides and use the same supported book formats. Starting max health sets the base health attribute once, at selection. Kitchen Sink has an empty kit. `extraData()` supplies origin-wide configuration, while `playerData()` is stored per player. Both return copies.

- `OriginApi.currentOrigin(player)` returns the saved ID, if the player has selected one.
- `OriginApi.currentDefinition(player)` returns the current definition for that ID, if it is registered.
- `OriginApi.updatePlayerData(serverPlayer, tag -> tag.putBoolean("example:quest_started", true))` stores quest-specific data on the server thread.
- Subscribe to `OriginSelectedEvent` on the Forge event bus to act once after the player reaches the Overworld and receives the starting kit. Its `player()` and `origin()` methods expose the player and the applied definition.

## Resetting a player

`/origin reset <player>` is available to operators and singleplayer hosts with commands enabled. It sends a confirmation to the connected target. The target can cancel, or hold the reset button for 2.5 seconds. The `--force` suffix starts the reset immediately.

The reset moves the player to Zero and clears their vanilla inventory, ender chest, progression, persistent Forge data, default-backed capabilities, Adapt profile, archived books, and the supported mod integrations. It keeps the player's UUID. Players in a shared FTB party leave before their personal quest data is cleared. If the player owns a shared party, ownership passes to the highest-ranked remaining member with UUID used to break ties. A one-player party keeps its identity and claims.

Subscribe to `OriginPlayerResetEvent` to clear external progression keyed to the player. This event runs on the server thread in Zero and can run again if a reset is interrupted. Make the handler idempotent and limit it to the target's records. Progress stored in a mod's separate database needs an integration if a fresh Forge capability does not cover it.
