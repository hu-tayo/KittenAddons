# KittenAddons nightly work

## Ragnarock window damage

Implemented. The window uses the existing successful-cast signal and measures nearby armor stand damage for ten seconds. A second successful cast reports the earlier result and starts a fresh window. Stands loaded at cast time are excluded. Nearby damage from party members can contribute to the total. The existing Strength announcement retains its own settings and cooldown. Window party announcements default off.

In game, enable Ragnarock and Show Rag window damage, cast Rag on a mob pack, then attack within ten seconds. Check local chat and search `logs/latest.log` for `[RagDmgDebug]`. Try a cast without hitting anything. Enable the separate party announcement to check the result in party chat and look for its `[RagDebug]` status.

## Cat Ears

Pending.

## Extra modules

Pending.

## Final verification

Pending.
