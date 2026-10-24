# Animal Pens 2.5.3

#### Changes:
- Centralize variant storage to be inside overworld data folder.
- Fixes a potential issue with parsing incomplete mob NBT data.
- Fixes a potential packet exploit that would trigger world updates outside player range.
- Fixes a potential packet exploit that would allot to change protection for pen with arbitrary UUID.
- Fixes interaction reported result if they do not have cooldown. 
- Fixes dispenser interaction with single bucket/bowl.
- Implement interaction data registry sync with clients on reload.
- Fixes bucketable interaction bypassing protected limit.
- Reduces duplicated animal variants on merging two containers. 
- Fixes turtle scute drop amount when reached max amount of animals in pen.