# org.bukkit.Chunk

빠진 추상 멤버 23개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## addPluginChunkTicket(Lorg/bukkit/plugin/Plugin;)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #93                 // Method getWorld:()Lorg/bukkit/World;
4: aload_0
5: invokevirtual #127                // Method getX:()I
8: aload_0
9: invokevirtual #129                // Method getZ:()I
12: aload_1
13: invokeinterface #379,  4          // InterfaceMethod org/bukkit/World.addPluginChunkTicket:(IILorg/bukkit/plugin/Plugin;)Z
18: ireturn
```

## contains(Lorg/bukkit/block/Biome;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/chunk/ChunkAccess.getSections()[Lnet/minecraft/world/level/chunk/LevelChunkSection;` — 구현
  - `net/minecraft/world/level/chunk/LevelChunkSection.getBiomes()Lnet/minecraft/world/level/chunk/PalettedContainerRO;` — 구현
  - `net/minecraft/world/level/chunk/PalettedContainerRO.maybeHas(Ljava/util/function/Predicate;)Z` — 구현

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #449                // String Biome cannot be null
12: invokestatic  #401                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: getstatic     #452                // Field net/minecraft/world/level/chunk/status/ChunkStatus.BIOMES:Lnet/minecraft/world/level/chunk/status/ChunkStatus;
19: invokevirtual #208                // Method getHandle:(Lnet/minecraft/world/level/chunk/status/ChunkStatus;)Lnet/minecraft/world/level/chunk/ChunkAccess;
22: astore_2
23: aload_1
24: invokestatic  #458                // Method org/bukkit/craftbukkit/block/CraftBiome.bukkitToMinecraftHolder:(Lorg/bukkit/block/Biome;)Lnet/minecraft/core/Holder;
27: invokestatic  #423                // Method com/google/common/base/Predicates.equalTo:(Ljava/lang/Object;)Lcom/google/common/base/Predicate;
30: astore_3
31: aload_2
32: invokevirtual #427                // Method net/minecraft/world/level/chunk/ChunkAccess.getSections:()[Lnet/minecraft/world/level/chunk/LevelChunkSection;
35: astore        4
37: aload         4
39: arraylength
40: istore        5
42: iconst_0
43: istore        6
45: iload         6
47: iload         5
49: if_icmpge     86
52: aload         4
54: iload         6
56: aaload
57: astore        7
59: aload         7
61: ifnull        80
64: aload         7
66: invokevirtual #464                // Method net/minecraft/world/level/chunk/LevelChunkSection.getBiomes:()Lnet/minecraft/world/level/chunk/PalettedContainerRO;
69: aload_3
70: invokeinterface #467,  2          // InterfaceMethod net/minecraft/world/level/chunk/PalettedContainerRO.maybeHas:(Ljava/util/function/Predicate;)Z
75: ifeq          80
78: iconst_1
79: ireturn
80: iinc          6, 1
83: goto          45
86: iconst_0
87: ireturn
```

## contains(Lorg/bukkit/block/data/BlockData;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/chunk/ChunkAccess.getSections()[Lnet/minecraft/world/level/chunk/LevelChunkSection;` — 구현
  - `net/minecraft/world/level/chunk/LevelChunkSection.getStates()Lnet/minecraft/world/level/chunk/PalettedContainer;` — 구현
  - `net/minecraft/world/level/chunk/PalettedContainer.maybeHas(Ljava/util/function/Predicate;)Z` — 구현

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #412                // String Block cannot be null
12: invokestatic  #401                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: checkcast     #414                // class org/bukkit/craftbukkit/block/data/CraftBlockData
19: invokevirtual #417                // Method org/bukkit/craftbukkit/block/data/CraftBlockData.getState:()Lnet/minecraft/world/level/block/state/BlockState;
22: invokestatic  #423                // Method com/google/common/base/Predicates.equalTo:(Ljava/lang/Object;)Lcom/google/common/base/Predicate;
25: astore_2
26: aload_0
27: getstatic     #206                // Field net/minecraft/world/level/chunk/status/ChunkStatus.FULL:Lnet/minecraft/world/level/chunk/status/ChunkStatus;
30: invokevirtual #208                // Method getHandle:(Lnet/minecraft/world/level/chunk/status/ChunkStatus;)Lnet/minecraft/world/level/chunk/ChunkAccess;
33: invokevirtual #427                // Method net/minecraft/world/level/chunk/ChunkAccess.getSections:()[Lnet/minecraft/world/level/chunk/LevelChunkSection;
36: astore_3
37: aload_3
38: arraylength
39: istore        4
41: iconst_0
42: istore        5
44: iload         5
46: iload         4
48: if_icmpge     82
51: aload_3
52: iload         5
54: aaload
55: astore        6
57: aload         6
59: ifnull        76
62: aload         6
64: invokevirtual #437                // Method net/minecraft/world/level/chunk/LevelChunkSection.getStates:()Lnet/minecraft/world/level/chunk/PalettedContainer;
67: aload_2
68: invokevirtual #441                // Method net/minecraft/world/level/chunk/PalettedContainer.maybeHas:(Ljava/util/function/Predicate;)Z
71: ifeq          76
74: iconst_1
75: ireturn
76: iinc          5, 1
79: goto          44
82: iconst_0
83: ireturn
```

## getChunkSnapshot()Lorg/bukkit/ChunkSnapshot;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iconst_1
2: iconst_0
3: iconst_0
4: invokevirtual #475                // Method getChunkSnapshot:(ZZZ)Lorg/bukkit/ChunkSnapshot;
7: areturn
```

## getChunkSnapshot(ZZZ)Lorg/bukkit/ChunkSnapshot;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iload_1
2: iload_2
3: iload_3
4: iconst_1
5: invokevirtual #478                // Method getChunkSnapshot:(ZZZZ)Lorg/bukkit/ChunkSnapshot;
8: areturn
```

## getChunkSnapshot(ZZZZ)Lorg/bukkit/ChunkSnapshot;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/chunk/ChunkAccess.getSections()[Lnet/minecraft/world/level/chunk/LevelChunkSection;` — 구현
  - `net/minecraft/server/level/ServerLevel.registryAccess()Lnet/minecraft/core/RegistryAccess;` — 없음
  - `net/minecraft/core/RegistryAccess.registryOrThrow(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/core/Registry;` — 구현
  - `net/minecraft/world/level/chunk/LevelChunkSection.hasOnlyAir()Z` — 구현
  - `net/minecraft/world/level/chunk/LevelChunkSection.getStates()Lnet/minecraft/world/level/chunk/PalettedContainer;` — 구현
  - `net/minecraft/world/level/chunk/PalettedContainer.copy()Lnet/minecraft/world/level/chunk/PalettedContainer;` — 구현
  - `net/minecraft/server/level/ServerLevel.getLightEngine()Lnet/minecraft/world/level/lighting/LevelLightEngine;` — 없음
  - `net/minecraft/world/level/lighting/LevelLightEngine.getLayerListener(Lnet/minecraft/world/level/LightLayer;)Lnet/minecraft/world/level/lighting/LayerLightEventListener;` — 구현
  - `net/minecraft/world/level/chunk/ChunkAccess.getSectionYFromSectionIndex(I)I` — 없음
  - `net/minecraft/core/SectionPos.of(III)Lnet/minecraft/core/SectionPos;` — 구현
  - `net/minecraft/world/level/lighting/LayerLightEventListener.getDataLayerData(Lnet/minecraft/core/SectionPos;)Lnet/minecraft/world/level/chunk/DataLayer;` — 구현
  - `net/minecraft/server/level/ServerLevel.dimensionType()Lnet/minecraft/world/level/dimension/DimensionType;` — 없음
  - `net/minecraft/world/level/dimension/DimensionType.hasSkyLight()Z` — 구현
  - `net/minecraft/world/level/chunk/DataLayer.getData()[B` — 구현
  - `net/minecraft/world/level/chunk/LevelChunkSection.getBiomes()Lnet/minecraft/world/level/chunk/PalettedContainerRO;` — 구현
  - `net/minecraft/world/level/levelgen/Heightmap.<init>(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/Heightmap$Types;)V` — 구현
  - `net/minecraft/world/level/levelgen/Heightmap.getRawData()[J` — 구현
  - `net/minecraft/world/level/levelgen/Heightmap.setRawData(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/Heightmap$Types;[J)V` — 구현
  - `net/minecraft/world/level/chunk/ChunkAccess.getMinBuildHeight()I` — 구현
  - `net/minecraft/world/level/chunk/ChunkAccess.getMaxBuildHeight()I` — 없음

```
0: aload_0
1: getstatic     #206                // Field net/minecraft/world/level/chunk/status/ChunkStatus.FULL:Lnet/minecraft/world/level/chunk/status/ChunkStatus;
4: invokevirtual #208                // Method getHandle:(Lnet/minecraft/world/level/chunk/status/ChunkStatus;)Lnet/minecraft/world/level/chunk/ChunkAccess;
7: astore        5
9: aload         5
11: invokevirtual #427                // Method net/minecraft/world/level/chunk/ChunkAccess.getSections:()[Lnet/minecraft/world/level/chunk/LevelChunkSection;
14: astore        6
16: aload         6
18: arraylength
19: anewarray     #27                 // class net/minecraft/world/level/chunk/PalettedContainer
22: astore        7
24: iload         4
26: ifeq          38
29: aload         6
31: arraylength
32: anewarray     #482                // class "[B"
35: goto          39
38: aconst_null
39: astore        8
41: iload         4
43: ifeq          55
46: aload         6
48: arraylength
49: anewarray     #482                // class "[B"
52: goto          56
55: aconst_null
56: astore        9
58: aload         6
60: arraylength
61: newarray       boolean
63: astore        10
65: iload_2
66: ifne          73
69: iload_3
70: ifeq          82
73: aload         6
75: arraylength
76: anewarray     #27                 // class net/minecraft/world/level/chunk/PalettedContainer
79: goto          83
82: aconst_null
83: astore        11
85: aload_0
86: getfield      #66                 // Field worldServer:Lnet/minecraft/server/level/ServerLevel;
89: invokevirtual #494                // Method net/minecraft/server/level/ServerLevel.registryAccess:()Lnet/minecraft/core/RegistryAccess;
92: getstatic     #500                // Field net/minecraft/core/registries/Registries.BIOME:Lnet/minecraft/resources/ResourceKey;
95: invokeinterface #506,  2          // InterfaceMethod net/minecraft/core/RegistryAccess.registryOrThrow:(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/core/Registry;
100: astore        12
102: iconst_0
103: istore        13
105: iload         13
107: aload         6
109: arraylength
110: if_icmpge     378
113: aload         10
115: iload         13
117: aload         6
119: iload         13
121: aaload
122: invokevirtual #511                // Method net/minecraft/world/level/chunk/LevelChunkSection.hasOnlyAir:()Z
125: bastore
126: aload         10
128: iload         13
130: baload
131: ifne          153
134: aload         7
136: iload         13
138: aload         6
140: iload         13
142: aaload
143: invokevirtual #437                // Method net/minecraft/world/level/chunk/LevelChunkSection.getStates:()Lnet/minecraft/world/level/chunk/PalettedContainer;
146: invokevirtual #514                // Method net/minecraft/world/level/chunk/PalettedContainer.copy:()Lnet/minecraft/world/level/chunk/PalettedContainer;
149: aastore
150: goto          161
153: aload         7
155: iload         13
157: getstatic     #516                // Field emptyBlockIDs:Lnet/minecraft/world/level/chunk/PalettedContainer;
160: aastore
161: iload         4
163: ifeq          348
166: aload_0
... (생략)
```

## getInhabitedTime()J

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/chunk/ChunkAccess.getInhabitedTime()J` — 없음

```
0: aload_0
1: getstatic     #294                // Field net/minecraft/world/level/chunk/status/ChunkStatus.EMPTY:Lnet/minecraft/world/level/chunk/status/ChunkStatus;
4: invokevirtual #208                // Method getHandle:(Lnet/minecraft/world/level/chunk/status/ChunkStatus;)Lnet/minecraft/world/level/chunk/ChunkAccess;
7: invokevirtual #393                // Method net/minecraft/world/level/chunk/ChunkAccess.getInhabitedTime:()J
10: lreturn
```

## getLoadLevel()Lorg/bukkit/Chunk$LoadLevel;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getChunkIfLoaded(II)Lnet/minecraft/world/level/chunk/LevelChunk;` — 없음
  - `net/minecraft/world/level/chunk/LevelChunk.getFullStatus()Lnet/minecraft/server/level/FullChunkStatus;` — 구현
  - `net/minecraft/server/level/FullChunkStatus.ordinal()I` — 없음

```
0: aload_0
1: getfield      #66                 // Field worldServer:Lnet/minecraft/server/level/ServerLevel;
4: aload_0
5: invokevirtual #127                // Method getX:()I
8: aload_0
9: invokevirtual #129                // Method getZ:()I
12: invokevirtual #101                // Method net/minecraft/server/level/ServerLevel.getChunkIfLoaded:(II)Lnet/minecraft/world/level/chunk/LevelChunk;
15: astore_1
16: aload_1
17: ifnonnull     24
20: getstatic     #642                // Field org/bukkit/Chunk$LoadLevel.UNLOADED:Lorg/bukkit/Chunk$LoadLevel;
23: areturn
24: invokestatic  #646                // Method org/bukkit/Chunk$LoadLevel.values:()[Lorg/bukkit/Chunk$LoadLevel;
27: aload_1
28: invokevirtual #650                // Method net/minecraft/world/level/chunk/LevelChunk.getFullStatus:()Lnet/minecraft/server/level/FullChunkStatus;
31: invokevirtual #655                // Method net/minecraft/server/level/FullChunkStatus.ordinal:()I
34: aaload
35: areturn
```

## getPlayersSeeingChunk()Ljava/util/Collection;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #93                 // Method getWorld:()Lorg/bukkit/World;
4: aload_0
5: invokeinterface #671,  2          // InterfaceMethod org/bukkit/World.getPlayersSeeingChunk:(Lorg/bukkit/Chunk;)Ljava/util/Collection;
10: areturn
```

## getPluginChunkTickets()Ljava/util/Collection;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #93                 // Method getWorld:()Lorg/bukkit/World;
4: aload_0
5: invokevirtual #127                // Method getX:()I
8: aload_0
9: invokevirtual #129                // Method getZ:()I
12: invokeinterface #390,  3          // InterfaceMethod org/bukkit/World.getPluginChunkTickets:(II)Ljava/util/Collection;
17: areturn
```

## getStructures()Ljava/util/Collection;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #168                // Method getCraftWorld:()Lorg/bukkit/craftbukkit/CraftWorld;
4: aload_0
5: invokevirtual #127                // Method getX:()I
8: aload_0
9: invokevirtual #129                // Method getZ:()I
12: invokevirtual #659                // Method org/bukkit/craftbukkit/CraftWorld.getStructures:(II)Ljava/util/Collection;
15: areturn
```

## getStructures(Lorg/bukkit/generator/structure/Structure;)Ljava/util/Collection;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #168                // Method getCraftWorld:()Lorg/bukkit/craftbukkit/CraftWorld;
4: aload_0
5: invokevirtual #127                // Method getX:()I
8: aload_0
9: invokevirtual #129                // Method getZ:()I
12: aload_1
13: invokevirtual #664                // Method org/bukkit/craftbukkit/CraftWorld.getStructures:(IILorg/bukkit/generator/structure/Structure;)Ljava/util/Collection;
16: areturn
```

## getTileEntities(Ljava/util/function/Predicate;Z)Ljava/util/Collection;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getWorld()Lorg/bukkit/craftbukkit/CraftWorld;` — 없음
  - `net/minecraft/core/BlockPos.getX()I` — 구현
  - `net/minecraft/core/BlockPos.getY()I` — 구현
  - `net/minecraft/core/BlockPos.getZ()I` — 구현

```
0: aload_1
1: ldc_w         #264                // String blockPredicate
4: invokestatic  #270                // Method com/google/common/base/Preconditions.checkNotNull:(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
7: pop
8: aload_0
9: invokevirtual #195                // Method isLoaded:()Z
12: ifne          33
15: aload_0
16: invokevirtual #93                 // Method getWorld:()Lorg/bukkit/World;
19: aload_0
20: getfield      #75                 // Field x:I
23: aload_0
24: getfield      #78                 // Field z:I
27: invokeinterface #201,  3          // InterfaceMethod org/bukkit/World.getChunkAt:(II)Lorg/bukkit/Chunk;
32: pop
33: aload_0
34: getstatic     #206                // Field net/minecraft/world/level/chunk/status/ChunkStatus.FULL:Lnet/minecraft/world/level/chunk/status/ChunkStatus;
37: invokevirtual #208                // Method getHandle:(Lnet/minecraft/world/level/chunk/status/ChunkStatus;)Lnet/minecraft/world/level/chunk/ChunkAccess;
40: astore_3
41: new           #272                // class java/util/ArrayList
44: dup
45: invokespecial #273                // Method java/util/ArrayList."<init>":()V
48: astore        4
50: aload_3
51: getfield      #212                // Field net/minecraft/world/level/chunk/ChunkAccess.blockEntities:Ljava/util/Map;
54: invokeinterface #223,  1          // InterfaceMethod java/util/Map.keySet:()Ljava/util/Set;
59: invokeinterface #229,  1          // InterfaceMethod java/util/Set.iterator:()Ljava/util/Iterator;
64: astore        5
66: aload         5
68: invokeinterface #236,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
73: ifeq          145
76: aload         5
78: invokeinterface #240,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
83: checkcast     #157                // class net/minecraft/core/BlockPos
86: astore        6
88: aload_0
89: getfield      #66                 // Field worldServer:Lnet/minecraft/server/level/ServerLevel;
92: invokevirtual #90                 // Method net/minecraft/server/level/ServerLevel.getWorld:()Lorg/bukkit/craftbukkit/CraftWorld;
95: aload         6
97: invokevirtual #241                // Method net/minecraft/core/BlockPos.getX:()I
100: aload         6
102: invokevirtual #244                // Method net/minecraft/core/BlockPos.getY:()I
105: aload         6
107: invokevirtual #245                // Method net/minecraft/core/BlockPos.getZ:()I
110: invokevirtual #248                // Method org/bukkit/craftbukkit/CraftWorld.getBlockAt:(III)Lorg/bukkit/block/Block;
113: astore        7
115: aload_1
116: aload         7
118: invokeinterface #281,  2          // InterfaceMethod java/util/function/Predicate.test:(Ljava/lang/Object;)Z
123: ifeq          142
126: aload         4
128: aload         7
130: iload_2
131: invokeinterface #254,  2          // InterfaceMethod org/bukkit/block/Block.getState:(Z)Lorg/bukkit/block/BlockState;
136: invokeinterface #284,  2          // InterfaceMethod java/util/List.add:(Ljava/lang/Object;)Z
141: pop
142: goto          66
145: aload         4
147: areturn
```

## getTileEntities(Z)[Lorg/bukkit/block/BlockState;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getWorld()Lorg/bukkit/craftbukkit/CraftWorld;` — 없음
  - `net/minecraft/core/BlockPos.getX()I` — 구현
  - `net/minecraft/core/BlockPos.getY()I` — 구현
  - `net/minecraft/core/BlockPos.getZ()I` — 구현

```
0: aload_0
1: invokevirtual #195                // Method isLoaded:()Z
4: ifne          25
7: aload_0
8: invokevirtual #93                 // Method getWorld:()Lorg/bukkit/World;
11: aload_0
12: getfield      #75                 // Field x:I
15: aload_0
16: getfield      #78                 // Field z:I
19: invokeinterface #201,  3          // InterfaceMethod org/bukkit/World.getChunkAt:(II)Lorg/bukkit/Chunk;
24: pop
25: iconst_0
26: istore_2
27: aload_0
28: getstatic     #206                // Field net/minecraft/world/level/chunk/status/ChunkStatus.FULL:Lnet/minecraft/world/level/chunk/status/ChunkStatus;
31: invokevirtual #208                // Method getHandle:(Lnet/minecraft/world/level/chunk/status/ChunkStatus;)Lnet/minecraft/world/level/chunk/ChunkAccess;
34: astore_3
35: aload_3
36: getfield      #212                // Field net/minecraft/world/level/chunk/ChunkAccess.blockEntities:Ljava/util/Map;
39: invokeinterface #217,  1          // InterfaceMethod java/util/Map.size:()I
44: anewarray     #219                // class org/bukkit/block/BlockState
47: astore        4
49: aload_3
50: getfield      #212                // Field net/minecraft/world/level/chunk/ChunkAccess.blockEntities:Ljava/util/Map;
53: invokeinterface #223,  1          // InterfaceMethod java/util/Map.keySet:()Ljava/util/Set;
58: invokeinterface #229,  1          // InterfaceMethod java/util/Set.iterator:()Ljava/util/Iterator;
63: astore        5
65: aload         5
67: invokeinterface #236,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
72: ifeq          128
75: aload         5
77: invokeinterface #240,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
82: checkcast     #157                // class net/minecraft/core/BlockPos
85: astore        6
87: aload         4
89: iload_2
90: iinc          2, 1
93: aload_0
94: getfield      #66                 // Field worldServer:Lnet/minecraft/server/level/ServerLevel;
97: invokevirtual #90                 // Method net/minecraft/server/level/ServerLevel.getWorld:()Lorg/bukkit/craftbukkit/CraftWorld;
100: aload         6
102: invokevirtual #241                // Method net/minecraft/core/BlockPos.getX:()I
105: aload         6
107: invokevirtual #244                // Method net/minecraft/core/BlockPos.getY:()I
110: aload         6
112: invokevirtual #245                // Method net/minecraft/core/BlockPos.getZ:()I
115: invokevirtual #248                // Method org/bukkit/craftbukkit/CraftWorld.getBlockAt:(III)Lorg/bukkit/block/Block;
118: iload_1
119: invokeinterface #254,  2          // InterfaceMethod org/bukkit/block/Block.getState:(Z)Lorg/bukkit/block/BlockState;
124: aastore
125: goto          65
128: aload         4
130: areturn
```

## isEntitiesLoaded()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.areEntitiesLoaded(J)Z` — 없음

```
0: aload_0
1: invokevirtual #168                // Method getCraftWorld:()Lorg/bukkit/craftbukkit/CraftWorld;
4: invokevirtual #171                // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
7: aload_0
8: getfield      #75                 // Field x:I
11: aload_0
12: getfield      #78                 // Field z:I
15: invokestatic  #177                // Method ca/spottedleaf/moonrise/common/util/CoordinateUtils.getChunkKey:(II)J
18: invokevirtual #181                // Method net/minecraft/server/level/ServerLevel.areEntitiesLoaded:(J)Z
21: ireturn
```

## isForceLoaded()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #93                 // Method getWorld:()Lorg/bukkit/World;
4: aload_0
5: invokevirtual #127                // Method getX:()I
8: aload_0
9: invokevirtual #129                // Method getZ:()I
12: invokeinterface #367,  3          // InterfaceMethod org/bukkit/World.isChunkForceLoaded:(II)Z
17: ireturn
```

## isGenerated()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/chunk/ChunkAccess.getPersistedStatus()Lnet/minecraft/world/level/chunk/status/ChunkStatus;` — 구현
  - `net/minecraft/world/level/chunk/status/ChunkStatus.isOrAfter(Lnet/minecraft/world/level/chunk/status/ChunkStatus;)Z` — 구현

```
0: aload_0
1: getstatic     #294                // Field net/minecraft/world/level/chunk/status/ChunkStatus.EMPTY:Lnet/minecraft/world/level/chunk/status/ChunkStatus;
4: invokevirtual #208                // Method getHandle:(Lnet/minecraft/world/level/chunk/status/ChunkStatus;)Lnet/minecraft/world/level/chunk/ChunkAccess;
7: astore_1
8: aload_1
9: invokevirtual #298                // Method net/minecraft/world/level/chunk/ChunkAccess.getPersistedStatus:()Lnet/minecraft/world/level/chunk/status/ChunkStatus;
12: getstatic     #206                // Field net/minecraft/world/level/chunk/status/ChunkStatus.FULL:Lnet/minecraft/world/level/chunk/status/ChunkStatus;
15: invokevirtual #302                // Method net/minecraft/world/level/chunk/status/ChunkStatus.isOrAfter:(Lnet/minecraft/world/level/chunk/status/ChunkStatus;)Z
18: ireturn
```

## isSlimeChunk()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.paperConfig()Lio/papermc/paper/configuration/WorldConfiguration;` — 없음
  - `net/minecraft/world/level/levelgen/WorldgenRandom.seedSlimeChunk(IIJJ)Lnet/minecraft/util/RandomSource;` — 클래스 없음
  - `net/minecraft/util/RandomSource.nextInt(I)I` — 구현

```
0: aload_0
1: getfield      #66                 // Field worldServer:Lnet/minecraft/server/level/ServerLevel;
4: invokevirtual #323                // Method net/minecraft/server/level/ServerLevel.paperConfig:()Lio/papermc/paper/configuration/WorldConfiguration;
7: getfield      #326                // Field io/papermc/paper/configuration/WorldConfiguration.entities:Lio/papermc/paper/configuration/WorldConfiguration$Entities;
10: getfield      #330                // Field io/papermc/paper/configuration/WorldConfiguration$Entities.spawning:Lio/papermc/paper/configuration/WorldConfiguration$Entities$Spawning;
13: getfield      #333                // Field io/papermc/paper/configuration/WorldConfiguration$Entities$Spawning.allChunksAreSlimeChunks:Z
16: ifne          60
19: aload_0
20: invokevirtual #127                // Method getX:()I
23: aload_0
24: invokevirtual #129                // Method getZ:()I
27: aload_0
28: invokevirtual #93                 // Method getWorld:()Lorg/bukkit/World;
31: invokeinterface #337,  1          // InterfaceMethod org/bukkit/World.getSeed:()J
36: aload_0
37: getfield      #66                 // Field worldServer:Lnet/minecraft/server/level/ServerLevel;
40: getfield      #343                // Field net/minecraft/world/level/Level.spigotConfig:Lorg/spigotmc/SpigotWorldConfig;
43: getfield      #348                // Field org/spigotmc/SpigotWorldConfig.slimeSeed:I
46: i2l
47: invokestatic  #354                // Method net/minecraft/world/level/levelgen/WorldgenRandom.seedSlimeChunk:(IIJJ)Lnet/minecraft/util/RandomSource;
50: bipush        10
52: invokeinterface #360,  2          // InterfaceMethod net/minecraft/util/RandomSource.nextInt:(I)I
57: ifne          64
60: iconst_1
61: goto          65
64: iconst_0
65: ireturn
```

## removePluginChunkTicket(Lorg/bukkit/plugin/Plugin;)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #93                 // Method getWorld:()Lorg/bukkit/World;
4: aload_0
5: invokevirtual #127                // Method getX:()I
8: aload_0
9: invokevirtual #129                // Method getZ:()I
12: aload_1
13: invokeinterface #384,  4          // InterfaceMethod org/bukkit/World.removePluginChunkTicket:(IILorg/bukkit/plugin/Plugin;)Z
18: ireturn
```

## setForceLoaded(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #93                 // Method getWorld:()Lorg/bukkit/World;
4: aload_0
5: invokevirtual #127                // Method getX:()I
8: aload_0
9: invokevirtual #129                // Method getZ:()I
12: iload_1
13: invokeinterface #373,  4          // InterfaceMethod org/bukkit/World.setChunkForceLoaded:(IIZ)V
18: return
```

## setInhabitedTime(J)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/chunk/ChunkAccess.setInhabitedTime(J)V` — 없음

```
0: lload_1
1: lconst_0
2: lcmp
3: iflt          10
6: iconst_1
7: goto          11
10: iconst_0
11: ldc_w         #397                // String ticks cannot be negative
14: invokestatic  #401                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
17: aload_0
18: getstatic     #404                // Field net/minecraft/world/level/chunk/status/ChunkStatus.STRUCTURE_STARTS:Lnet/minecraft/world/level/chunk/status/ChunkStatus;
21: invokevirtual #208                // Method getHandle:(Lnet/minecraft/world/level/chunk/status/ChunkStatus;)Lnet/minecraft/world/level/chunk/ChunkAccess;
24: lload_1
25: invokevirtual #406                // Method net/minecraft/world/level/chunk/ChunkAccess.setInhabitedTime:(J)V
28: return
```

## unload()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #93                 // Method getWorld:()Lorg/bukkit/World;
4: aload_0
5: invokevirtual #127                // Method getX:()I
8: aload_0
9: invokevirtual #129                // Method getZ:()I
12: invokeinterface #318,  3          // InterfaceMethod org/bukkit/World.unloadChunk:(II)Z
17: ireturn
```

## unload(Z)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftChunk`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftChunk.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #93                 // Method getWorld:()Lorg/bukkit/World;
4: aload_0
5: invokevirtual #127                // Method getX:()I
8: aload_0
9: invokevirtual #129                // Method getZ:()I
12: iload_1
13: invokeinterface #362,  4          // InterfaceMethod org/bukkit/World.unloadChunk:(IIZ)Z
18: ireturn
```

