# Animal Pens 2.6.0

#### Changes:
- Fixes issue with removing stored variants after last animal killed in pen.
- Fixes error report about incorrectly applied cooldown.
- Animal variant storage is centralized inside the overworld data folder.
- Adds Protection Condition that properly handles protected amount for animal pens.
- Adds information about "attacking" and "scutes" in the GUI.
- Separates interactions per interaction type.
- Adds config option for giving experience for killing animal.

#### Bug Fixes:
- Fixes a potential packet exploit that could trigger world updates outside of player range.
- Fixes a potential packet exploit that allowed changing pen protection to an arbitrary UUID.
- Interaction data is synced with clients after datapack reload.
- Fixes a potential issue with parsing incomplete mob NBT data.
- Fixes reported interaction result for interactions without a cooldown.
- Fixes dispenser interaction with a single bucket/bowl.
- Fixes bucketable interactions bypassing the protected animal amount.
- Fixes duplicated animal variants when merging two containers.
- Fixes turtle scute drop amount when the pen reaches the maximal animal amount.
- Fixes aviary transformation from one phase to another. 
