# Animal Pens 2.6.0

#### Changes:
- Adds a config option to disable experience drops when animals in pens are killed.
- Adds attack and scute information to the GUI. Animals without loot show experience as the attack result.
- Adds pages for decorations and splits long cooldown lines in the GUI.
- Animal variant storage is now kept in the overworld data folder.
- Pens are rendered only when needed, which improves performance.

#### Bug Fixes:
- Fixes two packet exploits: loading areas outside the player's range and changing pen protection to any player.
- Fixes interaction data not being synced with clients after a datapack reload.
- Fixes skipping interaction cooldowns by splitting a pen or depositing a cage into another pen.
- Fixes bucketable interactions bypassing the protected animal amount.
- Fixes turtle scute drops.
- Fixes duplicated and leftover animal variant data after merging cages.
- Fixes the dying animal not looking like the killed one.
- Fixes the wrong animal being shown after pressing the apply button.
- Fixes a possible error when a loot table drops an empty stack into a container below the pen.
- Fixes dispenser interactions with a single bucket or bowl.
- Fixes aquarium water and decorations missing or cut off with Sodium.
- Other small fixes.

#### API Changes:
- Interactions are split into one file per interaction type.
- Adds a `requirements` section to interactions. Unlike `conditions`, an interaction whose requirements are not met is skipped completely and shows no text.
- Adds an `ordering` field to interactions.
- Interactions without an interaction item now drop their loot when the cooldown ends, not when it starts.
- Adds a `protection` condition that respects the pen's protected amount.
- Item tags in interaction ingredients are now respected.
- Removes the deprecated `EntityFunction` API.
- Adds an addon API (`AnimalPenAddon`) that lets other mods add their own animal pens, aquariums and aviaries without mixins.
- Adds an `animal_pen:aquariums` block tag.
- Adds client mob animation and display offset hooks for addons. `MobDisplayAnimator` moved to the `api` package.
