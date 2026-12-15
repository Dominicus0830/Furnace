# org.bukkit.block.Jukebox

빠진 추상 멤버 11개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## eject()Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftJukebox`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftJukebox.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/JukeboxBlockEntity.getTheItem()Lnet/minecraft/world/item/ItemStack;` — 구현
  - `net/minecraft/world/item/ItemStack.isEmpty()Z` — 구현
  - `net/minecraft/world/level/block/entity/JukeboxBlockEntity.popOutTheItem()V` — 없음

```
0: aload_0
1: invokevirtual #228                // Method ensureNoWorldGeneration:()V
4: aload_0
5: invokevirtual #86                 // Method getTileEntityFromWorld:()Lnet/minecraft/world/level/block/entity/BlockEntity;
8: astore_1
9: aload_1
10: instanceof    #88                 // class net/minecraft/world/level/block/entity/JukeboxBlockEntity
13: ifne          18
16: iconst_0
17: ireturn
18: aload_1
19: checkcast     #88                 // class net/minecraft/world/level/block/entity/JukeboxBlockEntity
22: astore_2
23: aload_2
24: invokevirtual #92                 // Method net/minecraft/world/level/block/entity/JukeboxBlockEntity.getTheItem:()Lnet/minecraft/world/item/ItemStack;
27: invokevirtual #185                // Method net/minecraft/world/item/ItemStack.isEmpty:()Z
30: ifne          37
33: iconst_1
34: goto          38
37: iconst_0
38: istore_3
39: aload_2
40: invokevirtual #231                // Method net/minecraft/world/level/block/entity/JukeboxBlockEntity.popOutTheItem:()V
43: iload_3
44: ireturn
```

## getInventory()Lorg/bukkit/inventory/JukeboxInventory;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftJukebox`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftJukebox.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #44                 // Method isPlaced:()Z
4: ifne          12
7: aload_0
8: invokevirtual #46                 // Method getSnapshotInventory:()Lorg/bukkit/inventory/JukeboxInventory;
11: areturn
12: new           #30                 // class org/bukkit/craftbukkit/inventory/CraftInventoryJukebox
15: dup
16: aload_0
17: invokevirtual #49                 // Method getTileEntity:()Lnet/minecraft/world/level/block/entity/BlockEntity;
20: checkcast     #36                 // class net/minecraft/world/Container
23: invokespecial #39                 // Method org/bukkit/craftbukkit/inventory/CraftInventoryJukebox."<init>":(Lnet/minecraft/world/Container;)V
26: areturn
```

## getPlaying()Lorg/bukkit/Material;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftJukebox`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftJukebox.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #107                // Method getRecord:()Lorg/bukkit/inventory/ItemStack;
4: invokevirtual #110                // Method org/bukkit/inventory/ItemStack.getType:()Lorg/bukkit/Material;
7: areturn
```

## getRecord()Lorg/bukkit/inventory/ItemStack;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftJukebox`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftJukebox.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/JukeboxBlockEntity.getTheItem()Lnet/minecraft/world/item/ItemStack;` — 구현

```
0: aload_0
1: invokevirtual #34                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #88                 // class net/minecraft/world/level/block/entity/JukeboxBlockEntity
7: invokevirtual #92                 // Method net/minecraft/world/level/block/entity/JukeboxBlockEntity.getTheItem:()Lnet/minecraft/world/item/ItemStack;
10: astore_1
11: aload_1
12: invokestatic  #161                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asBukkitCopy:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/inventory/ItemStack;
15: areturn
```

## getSnapshotInventory()Lorg/bukkit/inventory/JukeboxInventory;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftJukebox`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftJukebox.java`
- 부르는 NMS 메서드: 없음

```
0: new           #30                 // class org/bukkit/craftbukkit/inventory/CraftInventoryJukebox
3: dup
4: aload_0
5: invokevirtual #34                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
8: checkcast     #36                 // class net/minecraft/world/Container
11: invokespecial #39                 // Method org/bukkit/craftbukkit/inventory/CraftInventoryJukebox."<init>":(Lnet/minecraft/world/Container;)V
14: areturn
```

## hasRecord()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftJukebox`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftJukebox.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/state/BlockState.getValue(Lnet/minecraft/world/level/block/state/properties/Property;)Ljava/lang/Comparable;` — 없음

```
0: aload_0
1: invokevirtual #133                // Method getHandle:()Lnet/minecraft/world/level/block/state/BlockState;
4: getstatic     #139                // Field net/minecraft/world/level/block/JukeboxBlock.HAS_RECORD:Lnet/minecraft/world/level/block/state/properties/BooleanProperty;
7: invokevirtual #145                // Method net/minecraft/world/level/block/state/BlockState.getValue:(Lnet/minecraft/world/level/block/state/properties/Property;)Ljava/lang/Comparable;
10: checkcast     #147                // class java/lang/Boolean
13: invokevirtual #150                // Method java/lang/Boolean.booleanValue:()Z
16: ifeq          33
19: aload_0
20: invokevirtual #152                // Method getPlaying:()Lorg/bukkit/Material;
23: invokevirtual #155                // Method org/bukkit/Material.isAir:()Z
26: ifne          33
29: iconst_1
30: goto          34
33: iconst_0
34: ireturn
```

## isPlaying()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftJukebox`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftJukebox.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/JukeboxBlockEntity.getSongPlayer()Lnet/minecraft/world/item/JukeboxSongPlayer;` — 없음
  - `net/minecraft/world/item/JukeboxSongPlayer.isPlaying()Z` — 클래스 없음

```
0: aload_0
1: invokevirtual #203                // Method requirePlaced:()V
4: aload_0
5: invokevirtual #86                 // Method getTileEntityFromWorld:()Lnet/minecraft/world/level/block/entity/BlockEntity;
8: astore_1
9: aload_1
10: instanceof    #88                 // class net/minecraft/world/level/block/entity/JukeboxBlockEntity
13: ifeq          35
16: aload_1
17: checkcast     #88                 // class net/minecraft/world/level/block/entity/JukeboxBlockEntity
20: astore_2
21: aload_2
22: invokevirtual #170                // Method net/minecraft/world/level/block/entity/JukeboxBlockEntity.getSongPlayer:()Lnet/minecraft/world/item/JukeboxSongPlayer;
25: invokevirtual #205                // Method net/minecraft/world/item/JukeboxSongPlayer.isPlaying:()Z
28: ifeq          35
31: iconst_1
32: goto          36
35: iconst_0
36: ireturn
```

## setPlaying(Lorg/bukkit/Material;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftJukebox`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftJukebox.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        11
4: aload_1
5: invokestatic  #118                // Method org/bukkit/craftbukkit/inventory/CraftItemType.bukkitToMinecraft:(Lorg/bukkit/Material;)Lnet/minecraft/world/item/Item;
8: ifnonnull     15
11: getstatic     #121                // Field org/bukkit/Material.AIR:Lorg/bukkit/Material;
14: astore_1
15: aload_0
16: new           #109                // class org/bukkit/inventory/ItemStack
19: dup
20: aload_1
21: invokespecial #123                // Method org/bukkit/inventory/ItemStack."<init>":(Lorg/bukkit/Material;)V
24: invokevirtual #127                // Method setRecord:(Lorg/bukkit/inventory/ItemStack;)V
27: return
```

## setRecord(Lorg/bukkit/inventory/ItemStack;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftJukebox`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftJukebox.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/JukeboxBlockEntity.getSongPlayer()Lnet/minecraft/world/item/JukeboxSongPlayer;` — 없음
  - `net/minecraft/world/item/JukeboxSongPlayer.getTicksSinceSongStarted()J` — 클래스 없음
  - `net/minecraft/world/level/block/entity/JukeboxBlockEntity.setSongItemWithoutPlaying(Lnet/minecraft/world/item/ItemStack;J)V` — 없음
  - `net/minecraft/world/item/ItemStack.isEmpty()Z` — 구현
  - `net/minecraft/world/level/block/state/BlockState.setValue(Lnet/minecraft/world/level/block/state/properties/Property;Ljava/lang/Comparable;)Ljava/lang/Object;` — 없음

```
0: aload_1
1: invokestatic  #166                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
4: astore_2
5: aload_0
6: invokevirtual #34                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
9: checkcast     #88                 // class net/minecraft/world/level/block/entity/JukeboxBlockEntity
12: astore_3
13: aload_3
14: aload_2
15: aload_3
16: invokevirtual #170                // Method net/minecraft/world/level/block/entity/JukeboxBlockEntity.getSongPlayer:()Lnet/minecraft/world/item/JukeboxSongPlayer;
19: invokevirtual #176                // Method net/minecraft/world/item/JukeboxSongPlayer.getTicksSinceSongStarted:()J
22: invokevirtual #180                // Method net/minecraft/world/level/block/entity/JukeboxBlockEntity.setSongItemWithoutPlaying:(Lnet/minecraft/world/item/ItemStack;J)V
25: aload_0
26: aload_0
27: getfield      #77                 // Field org/bukkit/craftbukkit/block/CraftBlockState.data:Lnet/minecraft/world/level/block/state/BlockState;
30: getstatic     #139                // Field net/minecraft/world/level/block/JukeboxBlock.HAS_RECORD:Lnet/minecraft/world/level/block/state/properties/BooleanProperty;
33: aload_2
34: invokevirtual #185                // Method net/minecraft/world/item/ItemStack.isEmpty:()Z
37: ifne          44
40: iconst_1
41: goto          45
44: iconst_0
45: invokestatic  #191                // Method java/lang/Boolean.valueOf:(Z)Ljava/lang/Boolean;
48: invokevirtual #195                // Method net/minecraft/world/level/block/state/BlockState.setValue:(Lnet/minecraft/world/level/block/state/properties/Property;Ljava/lang/Comparable;)Ljava/lang/Object;
51: checkcast     #141                // class net/minecraft/world/level/block/state/BlockState
54: putfield      #77                 // Field org/bukkit/craftbukkit/block/CraftBlockState.data:Lnet/minecraft/world/level/block/state/BlockState;
57: return
```

## startPlaying()Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftJukebox`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftJukebox.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/JukeboxBlockEntity.getTheItem()Lnet/minecraft/world/item/ItemStack;` — 구현
  - `net/minecraft/world/item/ItemStack.isEmpty()Z` — 구현
  - `net/minecraft/world/level/block/entity/JukeboxBlockEntity.tryForcePlaySong()V` — 없음

```
0: aload_0
1: invokevirtual #203                // Method requirePlaced:()V
4: aload_0
5: invokevirtual #86                 // Method getTileEntityFromWorld:()Lnet/minecraft/world/level/block/entity/BlockEntity;
8: astore_1
9: aload_1
10: instanceof    #88                 // class net/minecraft/world/level/block/entity/JukeboxBlockEntity
13: ifeq          24
16: aload_1
17: checkcast     #88                 // class net/minecraft/world/level/block/entity/JukeboxBlockEntity
20: astore_2
21: goto          26
24: iconst_0
25: ireturn
26: aload_2
27: invokevirtual #92                 // Method net/minecraft/world/level/block/entity/JukeboxBlockEntity.getTheItem:()Lnet/minecraft/world/item/ItemStack;
30: astore_3
31: aload_3
32: invokevirtual #185                // Method net/minecraft/world/item/ItemStack.isEmpty:()Z
35: ifne          45
38: aload_0
39: invokevirtual #209                // Method isPlaying:()Z
42: ifeq          47
45: iconst_0
46: ireturn
47: aload_2
48: invokevirtual #212                // Method net/minecraft/world/level/block/entity/JukeboxBlockEntity.tryForcePlaySong:()V
51: iconst_1
52: ireturn
```

## stopPlaying()V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftJukebox`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftJukebox.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/JukeboxBlockEntity.getSongPlayer()Lnet/minecraft/world/item/JukeboxSongPlayer;` — 없음
  - `net/minecraft/world/level/block/entity/BlockEntity.getLevel()Lnet/minecraft/world/level/Level;` — 구현
  - `net/minecraft/world/level/block/entity/BlockEntity.getBlockState()Lnet/minecraft/world/level/block/state/BlockState;` — 구현
  - `net/minecraft/world/item/JukeboxSongPlayer.stop(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/level/block/state/BlockState;)V` — 클래스 없음

```
0: aload_0
1: invokevirtual #203                // Method requirePlaced:()V
4: aload_0
5: invokevirtual #86                 // Method getTileEntityFromWorld:()Lnet/minecraft/world/level/block/entity/BlockEntity;
8: astore_1
9: aload_1
10: instanceof    #88                 // class net/minecraft/world/level/block/entity/JukeboxBlockEntity
13: ifeq          24
16: aload_1
17: checkcast     #88                 // class net/minecraft/world/level/block/entity/JukeboxBlockEntity
20: astore_2
21: goto          25
24: return
25: aload_2
26: invokevirtual #170                // Method net/minecraft/world/level/block/entity/JukeboxBlockEntity.getSongPlayer:()Lnet/minecraft/world/item/JukeboxSongPlayer;
29: aload_1
30: invokevirtual #217                // Method net/minecraft/world/level/block/entity/BlockEntity.getLevel:()Lnet/minecraft/world/level/Level;
33: aload_1
34: invokevirtual #220                // Method net/minecraft/world/level/block/entity/BlockEntity.getBlockState:()Lnet/minecraft/world/level/block/state/BlockState;
37: invokevirtual #224                // Method net/minecraft/world/item/JukeboxSongPlayer.stop:(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/level/block/state/BlockState;)V
40: return
```

