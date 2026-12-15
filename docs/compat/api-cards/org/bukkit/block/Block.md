# org.bukkit.block.Block

빠진 추상 멤버 3개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## applyBoneMeal(Lorg/bukkit/block/BlockFace;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBlock.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/Item.getDefaultInstance()Lnet/minecraft/world/item/ItemStack;` — 없음
  - `net/minecraft/world/phys/BlockHitResult.<init>(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/core/Direction;Lnet/minecraft/core/BlockPos;Z)V` — 구현
  - `net/minecraft/world/item/context/UseOnContext.<init>(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/phys/BlockHitResult;)V` — 구현
  - `net/minecraft/world/item/BoneMealItem.applyBonemeal(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;` — 없음
  - `net/minecraft/server/level/ServerLevel.checkCapturedTreeStateForObserverNotify(Lnet/minecraft/core/BlockPos;Lorg/bukkit/craftbukkit/block/CraftBlockState;)V` — 없음

```
0: aload_1
1: invokestatic  #463                // Method blockFaceToNotch:(Lorg/bukkit/block/BlockFace;)Lnet/minecraft/core/Direction;
4: astore_2
5: aconst_null
6: astore_3
7: aload_0
8: invokevirtual #664                // Method getCraftWorld:()Lorg/bukkit/craftbukkit/CraftWorld;
11: invokevirtual #666                // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
14: astore        4
16: new           #668                // class net/minecraft/world/item/context/UseOnContext
19: dup
20: aload         4
22: aconst_null
23: getstatic     #674                // Field net/minecraft/world/InteractionHand.MAIN_HAND:Lnet/minecraft/world/InteractionHand;
26: getstatic     #680                // Field net/minecraft/world/item/Items.BONE_MEAL:Lnet/minecraft/world/item/Item;
29: invokevirtual #686                // Method net/minecraft/world/item/Item.getDefaultInstance:()Lnet/minecraft/world/item/ItemStack;
32: new           #688                // class net/minecraft/world/phys/BlockHitResult
35: dup
36: getstatic     #694                // Field net/minecraft/world/phys/Vec3.ZERO:Lnet/minecraft/world/phys/Vec3;
39: aload_2
40: aload_0
41: invokevirtual #696                // Method getPosition:()Lnet/minecraft/core/BlockPos;
44: iconst_0
45: invokespecial #699                // Method net/minecraft/world/phys/BlockHitResult."<init>":(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/core/Direction;Lnet/minecraft/core/BlockPos;Z)V
48: invokespecial #702                // Method net/minecraft/world/item/context/UseOnContext."<init>":(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/phys/BlockHitResult;)V
51: astore        5
53: aload         4
55: iconst_1
56: putfield      #705                // Field net/minecraft/world/level/Level.captureTreeGeneration:Z
59: aload         5
61: invokestatic  #711                // Method net/minecraft/world/item/BoneMealItem.applyBonemeal:(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;
64: astore        6
66: aload         4
68: iconst_0
69: putfield      #705                // Field net/minecraft/world/level/Level.captureTreeGeneration:Z
72: aload         4
74: getfield      #715                // Field net/minecraft/world/level/Level.capturedBlockStates:Ljava/util/Map;
77: invokeinterface #720,  1          // InterfaceMethod java/util/Map.size:()I
82: ifle          275
85: getstatic     #726                // Field net/minecraft/world/level/block/SaplingBlock.treeType:Lorg/bukkit/TreeType;
88: astore        7
90: aconst_null
91: putstatic     #726                // Field net/minecraft/world/level/block/SaplingBlock.treeType:Lorg/bukkit/TreeType;
94: new           #728                // class java/util/ArrayList
97: dup
98: aload         4
100: getfield      #715                // Field net/minecraft/world/level/Level.capturedBlockStates:Ljava/util/Map;
103: invokeinterface #731,  1          // InterfaceMethod java/util/Map.values:()Ljava/util/Collection;
108: invokespecial #734                // Method java/util/ArrayList."<init>":(Ljava/util/Collection;)V
111: astore        8
113: aload         4
115: getfield      #715                // Field net/minecraft/world/level/Level.capturedBlockStates:Ljava/util/Map;
118: invokeinterface #737,  1          // InterfaceMethod java/util/Map.clear:()V
123: aconst_null
124: astore        9
126: aload         7
128: ifnull        160
131: new           #739                // class org/bukkit/event/world/StructureGrowEvent
134: dup
135: aload_0
136: invokevirtual #741                // Method getLocation:()Lorg/bukkit/Location;
139: aload         7
141: iconst_1
142: aconst_null
143: aload         8
145: invokespecial #744                // Method org/bukkit/event/world/StructureGrowEvent."<init>":(Lorg/bukkit/Location;Lorg/bukkit/TreeType;ZLorg/bukkit/entity/Player;Ljava/util/List;)V
148: astore        9
150: invokestatic  #750                // Method org/bukkit/Bukkit.getPluginManager:()Lorg/bukkit/plugin/PluginManager;
153: aload         9
155: invokeinterface #756,  2          // InterfaceMethod org/bukkit/plugin/PluginManager.callEvent:(Lorg/bukkit/event/Event;)V
160: new           #758                // class org/bukkit/event/block/BlockFertilizeEvent
163: dup
164: aload         4
166: aload_0
167: invokevirtual #696                // Method getPosition:()Lnet/minecraft/core/BlockPos;
170: invokestatic  #766                // Method at:(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;)Lorg/bukkit/craftbukkit/block/CraftBlock;
173: aconst_null
174: aload         8
176: invokespecial #769                // Method org/bukkit/event/block/BlockFertilizeEvent."<init>":(Lorg/bukkit/block/Block;Lorg/bukkit/entity/Player;Ljava/util/List;)V
179: astore_3
... (생략)
```

## getData()B

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBlock.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/LevelAccessor.getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;` — 없음

```
0: aload_0
1: getfield      #33                 // Field world:Lnet/minecraft/world/level/LevelAccessor;
4: aload_0
5: getfield      #41                 // Field position:Lnet/minecraft/core/BlockPos;
8: invokeinterface #55,  2           // InterfaceMethod net/minecraft/world/level/LevelAccessor.getBlockState:(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;
13: astore_1
14: aload_1
15: invokestatic  #174                // Method org/bukkit/craftbukkit/util/CraftMagicNumbers.toLegacyData:(Lnet/minecraft/world/level/block/state/BlockState;)B
18: ireturn
```

## isPreferredTool(Lorg/bukkit/inventory/ItemStack;)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #180                // Method getNMS:()Lnet/minecraft/world/level/block/state/BlockState;
4: astore_2
5: aload_1
6: invokestatic  #596                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
9: astore_3
10: aload_2
11: aload_3
12: invokestatic  #832                // Method org/bukkit/craftbukkit/block/data/CraftBlockData.isPreferredTool:(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/item/ItemStack;)Z
15: ireturn
```

