# Auram skill line API

Use `AuramSkills` to declare an Adapt skill line for an Auram integration and
control who has access to it. A typical integration declares a line once and
assigns it when a player finishes the mod's first meaningful action.

## Declare a line

Call `register` from shared mod setup before the first world starts. Register
the same definitions on each installation that provides the integration. The
returned resource ID is also the ID used in FTB Quests and Adapt. Start with
one durable ID per progression line since changing the ID gives Adapt a
different line to track.

```java
import art.arcane.auram.compat.adapt.AuramSkills;
import net.minecraft.resources.ResourceLocation;

public static final ResourceLocation THAUMATURGE = AuramSkills.register(
        "thaumaturge",
        "Thaumaturge",
        "Study essentia and master arcane crafting, alchemy, and infusion.",
        ResourceLocation.parse("minecraft:book"),
        0x9367c8
);
```

The ID above is `auram:thaumaturge`. This is an example declaration. Use a
single-segment lowercase path accepted by Adapt, an item registry ID for the
icon, and a 24-bit RGB color. Identical declarations return the same ID.
Conflicting declarations and new declarations after Adapt starts throw an
exception. Skills registered this way start with no adaptations and grant no
automatic XP.

## Assign or withdraw a line

Call these methods on the logical server thread with a real online
`ServerPlayer`. Use the player responsible for the action, such as the player
who completed the research. Repeated notifications for the same discovery are
safe.

```java
AuramSkills.Change result = AuramSkills.assign(player, THAUMATURGE);
boolean hasAccess = AuramSkills.isAssigned(player, THAUMATURGE);

// For an explicit reset of access or a temporary unlock.
AuramSkills.unassign(player, THAUMATURGE);
```

| Result | Meaning |
| --- | --- |
| `CHANGED` | The assignment changed and Adapt was asked to save the profile. |
| `UNCHANGED` | The player already had the requested assignment state. |
| `UNKNOWN_SKILL` | This ID was never declared through the Auram skill API. |
| `PLAYER_NOT_READY` | Adapt or the target player's profile is unavailable. Retry after the profile loads if the discovery was saved. |

An assigned line appears at level zero in Skills. Assignment itself grants no
XP, knowledge, or Power. Unassigning hides it and stops progression through
normal skill actions and quest rewards. Reassigning restores access at the
player's saved level with their prior XP and knowledge. Adapt permissions and
configuration still apply. Assignment changes are saved on the Adapt profile
and survive logouts and restarts. Callers working offline can record the
discovery in their own data and assign when that player is next online.

## Connect a chapter

Assign the line from the discovery hook before a quest grants XP or knowledge
for that line. A reward targeting an unassigned line stays claimable for later.
Level tasks count a managed line only while it is assigned. FTB Quests keeps an
already completed task in quest history. Existing Adapt skill IDs can still
be used by quest rewards and level requirements.

Use `auram:adapt_skill_xp` or `auram:adapt_knowledge` with the namespaced
`skill` field and a positive `amount`. Use `auram:adapt_skill_level` with
requirements such as `["auram:thaumaturge=5"]` for a later chapter entry.
Permanent `auram:adapt_power` rewards apply to the person's shared Power
budget.

For a new integration, verify first discovery at level zero, repeated
assignment, an XP reward after assignment, unassignment followed by
reassignment, and persistence after logging out and restarting the server.
