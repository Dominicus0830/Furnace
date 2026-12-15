# org.bukkit.World

빠진 추상 멤버 103개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## addPluginChunkTicket(IILorg/bukkit/plugin/Plugin;)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getChunkSource()Lnet/minecraft/server/level/ServerChunkCache;` — 구현
  - `net/minecraft/world/level/ChunkPos.<init>(II)V` — 구현
  - `net/minecraft/server/level/DistanceManager.addRegionTicketAtDistance(Lnet/minecraft/server/level/TicketType;Lnet/minecraft/world/level/ChunkPos;ILjava/lang/Object;)Z` — 클래스 없음

```
0: ldc_w         #1134               // String adding a faraway chunk ticket
3: iload_1
4: iload_2
5: invokestatic  #705                // Method warnUnsafeChunk:(Ljava/lang/String;II)V
8: aload_3
9: ifnull        16
12: iconst_1
13: goto          17
16: iconst_0
17: ldc_w         #1136               // String null plugin
20: invokestatic  #606                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
23: aload_3
24: invokeinterface #1139,  1         // InterfaceMethod org/bukkit/plugin/Plugin.isEnabled:()Z
29: ldc_w         #1141               // String plugin is not enabled
32: invokestatic  #606                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
35: aload_0
36: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
39: invokevirtual #709                // Method net/minecraft/server/level/ServerLevel.getChunkSource:()Lnet/minecraft/server/level/ServerChunkCache;
42: getfield      #989                // Field net/minecraft/server/level/ServerChunkCache.chunkMap:Lnet/minecraft/server/level/ChunkMap;
45: getfield      #1145               // Field net/minecraft/server/level/ChunkMap.distanceManager:Lnet/minecraft/server/level/ChunkMap$ChunkDistanceManager;
48: astore        4
50: aload         4
52: getstatic     #1148               // Field net/minecraft/server/level/TicketType.PLUGIN_TICKET:Lnet/minecraft/server/level/TicketType;
55: new           #953                // class net/minecraft/world/level/ChunkPos
58: dup
59: iload_1
60: iload_2
61: invokespecial #955                // Method net/minecraft/world/level/ChunkPos."<init>":(II)V
64: iconst_2
65: aload_3
66: invokevirtual #1154               // Method net/minecraft/server/level/DistanceManager.addRegionTicketAtDistance:(Lnet/minecraft/server/level/TicketType;Lnet/minecraft/world/level/ChunkPos;ILjava/lang/Object;)Z
69: ifeq          81
72: aload_0
73: iload_1
74: iload_2
75: invokevirtual #730                // Method getChunkAt:(II)Lorg/bukkit/Chunk;
78: pop
79: iconst_1
80: ireturn
81: iconst_0
82: ireturn
```

## createExplosion(DDDF)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: dload_1
2: dload_3
3: dload         5
5: fload         7
7: iconst_0
8: iconst_1
9: invokevirtual #1784               // Method createExplosion:(DDDFZZ)Z
12: ireturn
```

## createExplosion(DDDFZ)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: dload_1
2: dload_3
3: dload         5
5: fload         7
7: iload         8
9: iconst_1
10: invokevirtual #1784               // Method createExplosion:(DDDFZZ)Z
13: ireturn
```

## createExplosion(DDDFZZ)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: dload_1
2: dload_3
3: dload         5
5: fload         7
7: iload         8
9: iload         9
11: aconst_null
12: invokevirtual #1790               // Method createExplosion:(DDDFZZLorg/bukkit/entity/Entity;)Z
15: ireturn
```

## createExplosion(DDDFZZLorg/bukkit/entity/Entity;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.explode(Lnet/minecraft/world/entity/Entity;DDDFZLnet/minecraft/world/level/Level$ExplosionInteraction;)Lnet/minecraft/world/level/Explosion;` — 없음

```
0: iload         9
2: ifne          13
5: getstatic     #1795               // Field net/minecraft/world/level/Level$ExplosionInteraction.NONE:Lnet/minecraft/world/level/Level$ExplosionInteraction;
8: astore        11
10: goto          31
13: aload         10
15: ifnonnull     26
18: getstatic     #1798               // Field net/minecraft/world/level/Level$ExplosionInteraction.STANDARD:Lnet/minecraft/world/level/Level$ExplosionInteraction;
21: astore        11
23: goto          31
26: getstatic     #1801               // Field net/minecraft/world/level/Level$ExplosionInteraction.MOB:Lnet/minecraft/world/level/Level$ExplosionInteraction;
29: astore        11
31: aload_0
32: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
35: aload         10
37: ifnonnull     44
40: aconst_null
41: goto          52
44: aload         10
46: checkcast     #1803               // class org/bukkit/craftbukkit/entity/CraftEntity
49: invokevirtual #1806               // Method org/bukkit/craftbukkit/entity/CraftEntity.getHandle:()Lnet/minecraft/world/entity/Entity;
52: dload_1
53: dload_3
54: dload         5
56: fload         7
58: iload         8
60: aload         11
62: invokevirtual #1812               // Method net/minecraft/server/level/ServerLevel.explode:(Lnet/minecraft/world/entity/Entity;DDDFZLnet/minecraft/world/level/Level$ExplosionInteraction;)Lnet/minecraft/world/level/Explosion;
65: getfield      #1817               // Field net/minecraft/world/level/Explosion.wasCanceled:Z
68: ifne          75
71: iconst_1
72: goto          76
75: iconst_0
76: ireturn
```

## createExplosion(Lorg/bukkit/Location;F)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: fload_2
3: iconst_0
4: invokevirtual #1839               // Method createExplosion:(Lorg/bukkit/Location;FZ)Z
7: ireturn
```

## createExplosion(Lorg/bukkit/Location;FZ)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: fload_2
3: iload_3
4: iconst_1
5: invokevirtual #1842               // Method createExplosion:(Lorg/bukkit/Location;FZZ)Z
8: ireturn
```

## createExplosion(Lorg/bukkit/Location;FZZ)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: fload_2
3: iload_3
4: iload         4
6: aconst_null
7: invokevirtual #1845               // Method createExplosion:(Lorg/bukkit/Location;FZZLorg/bukkit/entity/Entity;)Z
10: ireturn
```

## createExplosion(Lorg/bukkit/Location;FZZLorg/bukkit/entity/Entity;)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1847               // String Location is null
12: invokestatic  #606                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: aload_1
17: invokevirtual #612                // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
20: invokevirtual #616                // Method equals:(Ljava/lang/Object;)Z
23: ldc_w         #1849               // String Location not in world
26: invokestatic  #606                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
29: aload_0
30: aload_1
31: invokevirtual #1358               // Method org/bukkit/Location.getX:()D
34: aload_1
35: invokevirtual #1361               // Method org/bukkit/Location.getY:()D
38: aload_1
39: invokevirtual #1363               // Method org/bukkit/Location.getZ:()D
42: fload_2
43: iload_3
44: iload         4
46: aload         5
48: invokevirtual #1790               // Method createExplosion:(DDDFZZLorg/bukkit/entity/Entity;)Z
51: ireturn
```

## createExplosion(Lorg/bukkit/entity/Entity;Lorg/bukkit/Location;FZZZ)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.explode(Lnet/minecraft/world/entity/Entity;DDDFZLnet/minecraft/world/level/Level$ExplosionInteraction;Ljava/util/function/Consumer;)Lnet/minecraft/world/level/Explosion;` — 없음

```
0: aload_0
1: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
4: aload_1
5: ifnull        18
8: aload_1
9: checkcast     #1803               // class org/bukkit/craftbukkit/entity/CraftEntity
12: invokevirtual #1806               // Method org/bukkit/craftbukkit/entity/CraftEntity.getHandle:()Lnet/minecraft/world/entity/Entity;
15: goto          19
18: aconst_null
19: aload_2
20: invokevirtual #1358               // Method org/bukkit/Location.getX:()D
23: aload_2
24: invokevirtual #1361               // Method org/bukkit/Location.getY:()D
27: aload_2
28: invokevirtual #1363               // Method org/bukkit/Location.getZ:()D
31: fload_3
32: iload         4
34: iload         5
36: ifeq          45
39: getstatic     #1801               // Field net/minecraft/world/level/Level$ExplosionInteraction.MOB:Lnet/minecraft/world/level/Level$ExplosionInteraction;
42: goto          48
45: getstatic     #1795               // Field net/minecraft/world/level/Level$ExplosionInteraction.NONE:Lnet/minecraft/world/level/Level$ExplosionInteraction;
48: iload         6
50: invokedynamic #1831,  0           // InvokeDynamic #18:accept:(Z)Ljava/util/function/Consumer;
55: invokevirtual #1834               // Method net/minecraft/server/level/ServerLevel.explode:(Lnet/minecraft/world/entity/Entity;DDDFZLnet/minecraft/world/level/Level$ExplosionInteraction;Ljava/util/function/Consumer;)Lnet/minecraft/world/level/Explosion;
58: getfield      #1817               // Field net/minecraft/world/level/Explosion.wasCanceled:Z
61: ifne          68
64: iconst_1
65: goto          69
68: iconst_0
69: ireturn
```

## findLightningRod(Lorg/bukkit/Location;)Lorg/bukkit/Location;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.findLightningRod(Lnet/minecraft/core/BlockPos;)Ljava/util/Optional;` — 없음

```
0: aload_0
1: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
4: aload_1
5: invokestatic  #1540               // Method io/papermc/paper/util/MCUtil.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
8: invokevirtual #1543               // Method net/minecraft/server/level/ServerLevel.findLightningRod:(Lnet/minecraft/core/BlockPos;)Ljava/util/Optional;
11: aload_0
12: invokedynamic #1552,  0           // InvokeDynamic #16:apply:(Lorg/bukkit/craftbukkit/CraftWorld;)Ljava/util/function/Function;
17: invokevirtual #1557               // Method java/util/Optional.map:(Ljava/util/function/Function;)Ljava/util/Optional;
20: aconst_null
21: invokevirtual #1560               // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
24: checkcast     #608                // class org/bukkit/Location
27: areturn
```

## findLightningTarget(Lorg/bukkit/Location;)Lorg/bukkit/Location;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.findLightningTargetAround(Lnet/minecraft/core/BlockPos;Z)Lnet/minecraft/core/BlockPos;` — 없음

```
0: aload_0
1: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
4: aload_1
5: invokestatic  #1540               // Method io/papermc/paper/util/MCUtil.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
8: iconst_1
9: invokevirtual #1565               // Method net/minecraft/server/level/ServerLevel.findLightningTargetAround:(Lnet/minecraft/core/BlockPos;Z)Lnet/minecraft/core/BlockPos;
12: astore_2
13: aload_2
14: ifnonnull     21
17: aconst_null
18: goto          29
21: aload_0
22: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
25: aload_2
26: invokestatic  #1569               // Method io/papermc/paper/util/MCUtil.toLocation:(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lorg/bukkit/Location;
29: areturn
```

## getAllowAnimals()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getChunkSource()Lnet/minecraft/server/level/ServerChunkCache;` — 구현

```
0: aload_0
1: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
4: invokevirtual #709                // Method net/minecraft/server/level/ServerLevel.getChunkSource:()Lnet/minecraft/server/level/ServerChunkCache;
7: getfield      #2518               // Field net/minecraft/server/level/ServerChunkCache.spawnFriendlies:Z
10: ireturn
```

## getAllowMonsters()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getChunkSource()Lnet/minecraft/server/level/ServerChunkCache;` — 구현

```
0: aload_0
1: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
4: invokevirtual #709                // Method net/minecraft/server/level/ServerLevel.getChunkSource:()Lnet/minecraft/server/level/ServerChunkCache;
7: getfield      #2522               // Field net/minecraft/server/level/ServerChunkCache.spawnEnemies:Z
10: ireturn
```

## getAmbientSpawnLimit()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2738               // Field org/bukkit/entity/SpawnCategory.AMBIENT:Lorg/bukkit/entity/SpawnCategory;
4: invokevirtual #2795               // Method getSpawnLimit:(Lorg/bukkit/entity/SpawnCategory;)I
7: ireturn
```

## getAnimalSpawnLimit()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2701               // Field org/bukkit/entity/SpawnCategory.ANIMAL:Lorg/bukkit/entity/SpawnCategory;
4: invokevirtual #2795               // Method getSpawnLimit:(Lorg/bukkit/entity/SpawnCategory;)I
7: ireturn
```

## getChunkAt(IIZ)Lorg/bukkit/Chunk;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: iload_3
1: ifeq          11
4: aload_0
5: iload_1
6: iload_2
7: invokevirtual #730                // Method getChunkAt:(II)Lorg/bukkit/Chunk;
10: areturn
11: new           #723                // class org/bukkit/craftbukkit/CraftChunk
14: dup
15: aload_0
16: invokevirtual #322                // Method getHandle:()Lnet/minecraft/server/level/ServerLevel;
19: iload_1
20: iload_2
21: invokespecial #733                // Method org/bukkit/craftbukkit/CraftChunk."<init>":(Lnet/minecraft/server/level/ServerLevel;II)V
24: areturn
```

## getChunkCount()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ChunkHolder.getTickingChunk()Lnet/minecraft/world/level/chunk/LevelChunk;` — 구현

```
0: iconst_0
1: istore_1
2: aload_0
3: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
6: invokestatic  #283                // Method ca/spottedleaf/moonrise/common/util/ChunkSystem.getVisibleChunkHolders:(Lnet/minecraft/server/level/ServerLevel;)Ljava/util/List;
9: invokeinterface #286,  1          // InterfaceMethod java/util/List.iterator:()Ljava/util/Iterator;
14: astore_2
15: aload_2
16: invokeinterface #264,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
21: ifeq          47
24: aload_2
25: invokeinterface #268,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
30: checkcast     #55                 // class net/minecraft/server/level/ChunkHolder
33: astore_3
34: aload_3
35: invokevirtual #290                // Method net/minecraft/server/level/ChunkHolder.getTickingChunk:()Lnet/minecraft/world/level/chunk/LevelChunk;
38: ifnull        44
41: iinc          1, 1
44: goto          15
47: iload_1
48: ireturn
```

## getEmptyChunkSnapshot(IIZZ)Lorg/bukkit/ChunkSnapshot;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: iload_1
1: iload_2
2: aload_0
3: iload_3
4: iload         4
6: invokestatic  #2505               // Method org/bukkit/craftbukkit/CraftChunk.getEmptyChunkSnapshot:(IILorg/bukkit/craftbukkit/CraftWorld;ZZ)Lorg/bukkit/ChunkSnapshot;
9: areturn
```

## getEnderDragonBattle()Lorg/bukkit/boss/DragonBattle;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getDragonFight()Lnet/minecraft/world/level/dimension/end/EndDragonFight;` — 없음

```
0: aload_0
1: invokevirtual #322                // Method getHandle:()Lnet/minecraft/server/level/ServerLevel;
4: invokevirtual #3590               // Method net/minecraft/server/level/ServerLevel.getDragonFight:()Lnet/minecraft/world/level/dimension/end/EndDragonFight;
7: ifnonnull     14
10: aconst_null
11: goto          28
14: new           #3592               // class org/bukkit/craftbukkit/boss/CraftDragonBattle
17: dup
18: aload_0
19: invokevirtual #322                // Method getHandle:()Lnet/minecraft/server/level/ServerLevel;
22: invokevirtual #3590               // Method net/minecraft/server/level/ServerLevel.getDragonFight:()Lnet/minecraft/world/level/dimension/end/EndDragonFight;
25: invokespecial #3595               // Method org/bukkit/craftbukkit/boss/CraftDragonBattle."<init>":(Lnet/minecraft/world/level/dimension/end/EndDragonFight;)V
28: areturn
```

## getEntitiesByClass([Ljava/lang/Class;)Ljava/util/Collection;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: invokevirtual #1966               // Method getEntitiesByClasses:([Ljava/lang/Class;)Ljava/util/Collection;
5: areturn
```

## getEntityCount()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getEntities()Lnet/minecraft/world/level/entity/LevelEntityGetter;` — 구현
  - `net/minecraft/world/level/entity/LevelEntityGetter.getAll()Ljava/lang/Iterable;` — 구현
  - `net/minecraft/world/entity/Entity.isChunkLoaded()Z` — 없음

```
0: iconst_0
1: istore_1
2: aload_0
3: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
6: invokevirtual #247                // Method net/minecraft/server/level/ServerLevel.getEntities:()Lnet/minecraft/world/level/entity/LevelEntityGetter;
9: invokeinterface #253,  1          // InterfaceMethod net/minecraft/world/level/entity/LevelEntityGetter.getAll:()Ljava/lang/Iterable;
14: invokeinterface #259,  1          // InterfaceMethod java/lang/Iterable.iterator:()Ljava/util/Iterator;
19: astore_2
20: aload_2
21: invokeinterface #264,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
26: ifeq          52
29: aload_2
30: invokeinterface #268,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
35: checkcast     #270                // class net/minecraft/world/entity/Entity
38: astore_3
39: aload_3
40: invokevirtual #273                // Method net/minecraft/world/entity/Entity.isChunkLoaded:()Z
43: ifeq          49
46: iinc          1, 1
49: goto          20
52: iload_1
53: ireturn
```

## getForceLoadedChunks()Ljava/util/Collection;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getForcedChunks()Lit/unimi/dsi/fastutil/longs/LongSet;` — 없음
  - `net/minecraft/world/level/ChunkPos.getX(J)I` — 구현
  - `net/minecraft/world/level/ChunkPos.getZ(J)I` — 구현

```
0: new           #1324               // class java/util/HashSet
3: dup
4: invokespecial #1325               // Method java/util/HashSet."<init>":()V
7: astore_1
8: aload_0
9: invokevirtual #322                // Method getHandle:()Lnet/minecraft/server/level/ServerLevel;
12: invokevirtual #1305               // Method net/minecraft/server/level/ServerLevel.getForcedChunks:()Lit/unimi/dsi/fastutil/longs/LongSet;
15: invokeinterface #1328,  1         // InterfaceMethod it/unimi/dsi/fastutil/longs/LongSet.iterator:()Lit/unimi/dsi/fastutil/longs/LongIterator;
20: astore_2
21: aload_2
22: invokeinterface #264,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
27: ifeq          65
30: aload_2
31: invokeinterface #268,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
36: checkcast     #1330               // class java/lang/Long
39: invokevirtual #1333               // Method java/lang/Long.longValue:()J
42: lstore_3
43: aload_1
44: aload_0
45: lload_3
46: invokestatic  #1214               // Method net/minecraft/world/level/ChunkPos.getX:(J)I
49: lload_3
50: invokestatic  #1216               // Method net/minecraft/world/level/ChunkPos.getZ:(J)I
53: invokevirtual #730                // Method getChunkAt:(II)Lorg/bukkit/Chunk;
56: invokeinterface #1334,  2         // InterfaceMethod java/util/Set.add:(Ljava/lang/Object;)Z
61: pop
62: goto          21
65: aload_1
66: invokestatic  #1338               // Method java/util/Collections.unmodifiableCollection:(Ljava/util/Collection;)Ljava/util/Collection;
69: areturn
```

## getHighestBlockAt(II)Lorg/bukkit/block/Block;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iload_1
2: aload_0
3: iload_1
4: iload_2
5: invokevirtual #1880               // Method getHighestBlockYAt:(II)I
8: iload_2
9: invokevirtual #1854               // Method getBlockAt:(III)Lorg/bukkit/block/Block;
12: areturn
```

## getHighestBlockAt(IILorg/bukkit/HeightMap;)Lorg/bukkit/block/Block;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iload_1
2: aload_0
3: iload_1
4: iload_2
5: aload_3
6: invokevirtual #1897               // Method getHighestBlockYAt:(IILorg/bukkit/HeightMap;)I
9: iload_2
10: invokevirtual #1854               // Method getBlockAt:(III)Lorg/bukkit/block/Block;
13: areturn
```

## getHighestBlockAt(Lorg/bukkit/Location;)Lorg/bukkit/block/Block;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: invokevirtual #619                // Method org/bukkit/Location.getBlockX:()I
5: aload_1
6: invokevirtual #625                // Method org/bukkit/Location.getBlockZ:()I
9: invokevirtual #1882               // Method getHighestBlockAt:(II)Lorg/bukkit/block/Block;
12: areturn
```

## getHighestBlockAt(Lorg/bukkit/Location;Lorg/bukkit/HeightMap;)Lorg/bukkit/block/Block;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: invokevirtual #619                // Method org/bukkit/Location.getBlockX:()I
5: aload_1
6: invokevirtual #625                // Method org/bukkit/Location.getBlockZ:()I
9: aload_2
10: invokevirtual #1900               // Method getHighestBlockAt:(IILorg/bukkit/HeightMap;)Lorg/bukkit/block/Block;
13: areturn
```

## getInfiniburn()Ljava/util/Collection;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.dimensionType()Lnet/minecraft/world/level/dimension/DimensionType;` — 없음
  - `net/minecraft/world/level/dimension/DimensionType.infiniburn()Lnet/minecraft/tags/TagKey;` — 없음
  - `net/minecraft/core/DefaultedRegistry.getTagOrEmpty(Lnet/minecraft/tags/TagKey;)Ljava/lang/Iterable;` — 없음

```
0: getstatic     #3440               // Field net/minecraft/core/registries/BuiltInRegistries.BLOCK:Lnet/minecraft/core/DefaultedRegistry;
3: aload_0
4: invokevirtual #322                // Method getHandle:()Lnet/minecraft/server/level/ServerLevel;
7: invokevirtual #2533               // Method net/minecraft/server/level/ServerLevel.dimensionType:()Lnet/minecraft/world/level/dimension/DimensionType;
10: invokevirtual #3444               // Method net/minecraft/world/level/dimension/DimensionType.infiniburn:()Lnet/minecraft/tags/TagKey;
13: invokeinterface #3450,  2         // InterfaceMethod net/minecraft/core/DefaultedRegistry.getTagOrEmpty:(Lnet/minecraft/tags/TagKey;)Ljava/lang/Iterable;
18: invokeinterface #259,  1          // InterfaceMethod java/lang/Iterable.iterator:()Ljava/util/Iterator;
23: invokedynamic #3459,  0           // InvokeDynamic #24:apply:()Lcom/google/common/base/Function;
28: invokestatic  #3465               // Method com/google/common/collect/Iterators.transform:(Ljava/util/Iterator;Lcom/google/common/base/Function;)Ljava/util/Iterator;
31: invokestatic  #3471               // Method com/google/common/collect/Sets.newHashSet:(Ljava/util/Iterator;)Ljava/util/HashSet;
34: areturn
```

## getIntersectingChunks(Lorg/bukkit/util/BoundingBox;)Ljava/util/Collection;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: new           #463                // class java/util/ArrayList
3: dup
4: invokespecial #464                // Method java/util/ArrayList."<init>":()V
7: astore_2
8: aload_1
9: invokevirtual #1274               // Method org/bukkit/util/BoundingBox.getMinX:()D
12: invokestatic  #1280               // Method org/bukkit/util/NumberConversions.floor:(D)I
15: iconst_4
16: ishr
17: istore_3
18: aload_1
19: invokevirtual #1283               // Method org/bukkit/util/BoundingBox.getMaxX:()D
22: invokestatic  #1280               // Method org/bukkit/util/NumberConversions.floor:(D)I
25: iconst_4
26: ishr
27: istore        4
29: aload_1
30: invokevirtual #1286               // Method org/bukkit/util/BoundingBox.getMinZ:()D
33: invokestatic  #1280               // Method org/bukkit/util/NumberConversions.floor:(D)I
36: iconst_4
37: ishr
38: istore        5
40: aload_1
41: invokevirtual #1289               // Method org/bukkit/util/BoundingBox.getMaxZ:()D
44: invokestatic  #1280               // Method org/bukkit/util/NumberConversions.floor:(D)I
47: iconst_4
48: ishr
49: istore        6
51: iload_3
52: istore        7
54: iload         7
56: iload         4
58: if_icmpgt     100
61: iload         5
63: istore        8
65: iload         8
67: iload         6
69: if_icmpgt     94
72: aload_2
73: aload_0
74: iload         7
76: iload         8
78: iconst_0
79: invokevirtual #1291               // Method getChunkAt:(IIZ)Lorg/bukkit/Chunk;
82: invokeinterface #1293,  2         // InterfaceMethod java/util/List.add:(Ljava/lang/Object;)Z
87: pop
88: iinc          8, 1
91: goto          65
94: iinc          7, 1
97: goto          54
100: aload_2
101: areturn
```

## getMonsterSpawnLimit()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2714               // Field org/bukkit/entity/SpawnCategory.MONSTER:Lorg/bukkit/entity/SpawnCategory;
4: invokevirtual #2795               // Method getSpawnLimit:(Lorg/bukkit/entity/SpawnCategory;)I
7: ireturn
```

## getPVP()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
4: getfield      #2365               // Field net/minecraft/world/level/Level.pvpMode:Z
7: ireturn
```

## getPlayerCount()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.players()Ljava/util/List;` — 구현

```
0: aload_0
1: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
4: invokevirtual #316                // Method net/minecraft/server/level/ServerLevel.players:()Ljava/util/List;
7: invokeinterface #309,  1          // InterfaceMethod java/util/List.size:()I
12: ireturn
```

## getPlayersSeeingChunk(II)Ljava/util/Collection;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getChunkSource()Lnet/minecraft/server/level/ServerChunkCache;` — 구현
  - `net/minecraft/world/level/ChunkPos.<init>(II)V` — 구현
  - `net/minecraft/server/level/ChunkMap.getPlayers(Lnet/minecraft/world/level/ChunkPos;Z)Ljava/util/List;` — 구현

```
0: aload_0
1: iload_1
2: iload_2
3: invokevirtual #945                // Method isChunkLoaded:(II)Z
6: ifne          13
9: invokestatic  #1085               // Method java/util/Collections.emptySet:()Ljava/util/Set;
12: areturn
13: aload_0
14: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
17: invokevirtual #709                // Method net/minecraft/server/level/ServerLevel.getChunkSource:()Lnet/minecraft/server/level/ServerChunkCache;
20: getfield      #989                // Field net/minecraft/server/level/ServerChunkCache.chunkMap:Lnet/minecraft/server/level/ChunkMap;
23: new           #953                // class net/minecraft/world/level/ChunkPos
26: dup
27: iload_1
28: iload_2
29: invokespecial #955                // Method net/minecraft/world/level/ChunkPos."<init>":(II)V
32: iconst_0
33: invokevirtual #1086               // Method net/minecraft/server/level/ChunkMap.getPlayers:(Lnet/minecraft/world/level/ChunkPos;Z)Ljava/util/List;
36: astore_3
37: aload_3
38: invokeinterface #1015,  1         // InterfaceMethod java/util/List.isEmpty:()Z
43: ifeq          50
46: invokestatic  #1085               // Method java/util/Collections.emptySet:()Ljava/util/Set;
49: areturn
50: aload_3
51: invokeinterface #872,  1          // InterfaceMethod java/util/List.stream:()Ljava/util/stream/Stream;
56: invokedynamic #1089,  0           // InvokeDynamic #11:test:()Ljava/util/function/Predicate;
61: invokeinterface #894,  2          // InterfaceMethod java/util/stream/Stream.filter:(Ljava/util/function/Predicate;)Ljava/util/stream/Stream;
66: invokedynamic #1097,  0           // InvokeDynamic #12:apply:()Ljava/util/function/Function;
71: invokeinterface #396,  2          // InterfaceMethod java/util/stream/Stream.map:(Ljava/util/function/Function;)Ljava/util/stream/Stream;
76: invokestatic  #1103               // Method java/util/stream/Collectors.toUnmodifiableSet:()Ljava/util/stream/Collector;
79: invokeinterface #1107,  2         // InterfaceMethod java/util/stream/Stream.collect:(Ljava/util/stream/Collector;)Ljava/lang/Object;
84: checkcast     #1109               // class java/util/Collection
87: areturn
```

## getPlayersSeeingChunk(Lorg/bukkit/Chunk;)Ljava/util/Collection;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1076               // String chunk cannot be null
12: invokestatic  #606                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: aload_1
17: invokeinterface #926,  1          // InterfaceMethod org/bukkit/Chunk.getX:()I
22: aload_1
23: invokeinterface #927,  1          // InterfaceMethod org/bukkit/Chunk.getZ:()I
28: invokevirtual #1079               // Method getPlayersSeeingChunk:(II)Ljava/util/Collection;
31: areturn
```

## getPluginChunkTickets()Ljava/util/Map;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getChunkSource()Lnet/minecraft/server/level/ServerChunkCache;` — 구현
  - `net/minecraft/server/level/DistanceManager.getChunkHolderManager()Lca/spottedleaf/moonrise/patches/chunk_system/scheduling/ChunkHolderManager;` — 클래스 없음
  - `net/minecraft/util/SortedArraySet.iterator()Ljava/util/Iterator;` — 클래스 없음
  - `net/minecraft/server/level/Ticket.getType()Lnet/minecraft/server/level/TicketType;` — 클래스 없음
  - `net/minecraft/world/level/ChunkPos.getX(J)I` — 구현
  - `net/minecraft/world/level/ChunkPos.getZ(J)I` — 구현

```
0: new           #1017               // class java/util/HashMap
3: dup
4: invokespecial #1018               // Method java/util/HashMap."<init>":()V
7: astore_1
8: aload_0
9: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
12: invokevirtual #709                // Method net/minecraft/server/level/ServerLevel.getChunkSource:()Lnet/minecraft/server/level/ServerChunkCache;
15: getfield      #989                // Field net/minecraft/server/level/ServerChunkCache.chunkMap:Lnet/minecraft/server/level/ChunkMap;
18: getfield      #1145               // Field net/minecraft/server/level/ChunkMap.distanceManager:Lnet/minecraft/server/level/ChunkMap$ChunkDistanceManager;
21: astore_2
22: aload_2
23: invokevirtual #1176               // Method net/minecraft/server/level/DistanceManager.getChunkHolderManager:()Lca/spottedleaf/moonrise/patches/chunk_system/scheduling/ChunkHolderManager;
26: invokevirtual #1186               // Method ca/spottedleaf/moonrise/patches/chunk_system/scheduling/ChunkHolderManager.getTicketsCopy:()Lit/unimi/dsi/fastutil/longs/Long2ObjectOpenHashMap;
29: invokevirtual #1192               // Method it/unimi/dsi/fastutil/longs/Long2ObjectOpenHashMap.long2ObjectEntrySet:()Lit/unimi/dsi/fastutil/longs/Long2ObjectMap$FastEntrySet;
32: invokeinterface #1195,  1         // InterfaceMethod it/unimi/dsi/fastutil/longs/Long2ObjectMap$FastEntrySet.iterator:()Lit/unimi/dsi/fastutil/objects/ObjectIterator;
37: astore_3
38: aload_3
39: invokeinterface #264,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
44: ifeq          180
47: aload_3
48: invokeinterface #268,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
53: checkcast     #68                 // class it/unimi/dsi/fastutil/longs/Long2ObjectMap$Entry
56: astore        4
58: aload         4
60: invokeinterface #1199,  1         // InterfaceMethod it/unimi/dsi/fastutil/longs/Long2ObjectMap$Entry.getLongKey:()J
65: lstore        5
67: aload         4
69: invokeinterface #1202,  1         // InterfaceMethod it/unimi/dsi/fastutil/longs/Long2ObjectMap$Entry.getValue:()Ljava/lang/Object;
74: checkcast     #1204               // class net/minecraft/util/SortedArraySet
77: astore        7
79: aconst_null
80: astore        8
82: aload         7
84: invokevirtual #1205               // Method net/minecraft/util/SortedArraySet.iterator:()Ljava/util/Iterator;
87: astore        9
89: aload         9
91: invokeinterface #264,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
96: ifeq          177
99: aload         9
101: invokeinterface #268,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
106: checkcast     #1207               // class net/minecraft/server/level/Ticket
109: astore        10
111: aload         10
113: invokevirtual #1211               // Method net/minecraft/server/level/Ticket.getType:()Lnet/minecraft/server/level/TicketType;
116: getstatic     #1148               // Field net/minecraft/server/level/TicketType.PLUGIN_TICKET:Lnet/minecraft/server/level/TicketType;
119: if_acmpeq     125
122: goto          89
125: aload         8
127: ifnonnull     146
130: aload_0
131: lload         5
133: invokestatic  #1214               // Method net/minecraft/world/level/ChunkPos.getX:(J)I
136: lload         5
138: invokestatic  #1216               // Method net/minecraft/world/level/ChunkPos.getZ:(J)I
141: invokevirtual #730                // Method getChunkAt:(II)Lorg/bukkit/Chunk;
144: astore        8
146: aload_1
147: aload         10
149: getfield      #1220               // Field net/minecraft/server/level/Ticket.key:Ljava/lang/Object;
152: checkcast     #654                // class org/bukkit/plugin/Plugin
155: invokedynamic #1227,  0           // InvokeDynamic #13:apply:()Ljava/util/function/Function;
160: invokeinterface #1055,  3         // InterfaceMethod java/util/Map.computeIfAbsent:(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;
165: checkcast     #71                 // class com/google/common/collect/ImmutableList$Builder
168: aload         8
170: invokevirtual #1231               // Method com/google/common/collect/ImmutableList$Builder.add:(Ljava/lang/Object;)Lcom/google/common/collect/ImmutableList$Builder;
173: pop
174: goto          89
177: goto          38
180: aload_1
181: invokeinterface #1234,  1         // InterfaceMethod java/util/Map.entrySet:()Ljava/util/Set;
186: invokeinterface #369,  1          // InterfaceMethod java/util/Set.stream:()Ljava/util/stream/Stream;
191: invokedynamic #1241,  0           // InvokeDynamic #14:apply:()Ljava/util/function/Function;
196: invokedynamic #1248,  0           // InvokeDynamic #15:apply:()Ljava/util/function/Function;
201: invokestatic  #1254               // Method com/google/common/collect/ImmutableMap.toImmutableMap:(Ljava/util/function/Function;Ljava/util/function/Function;)Ljava/util/stream/Collector;
204: invokeinterface #1107,  2         // InterfaceMethod java/util/stream/Stream.collect:(Ljava/util/stream/Collector;)Ljava/lang/Object;
209: checkcast     #166                // class java/util/Map
212: areturn
```

## getPluginChunkTickets(II)Ljava/util/Collection;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getChunkSource()Lnet/minecraft/server/level/ServerChunkCache;` — 구현
  - `net/minecraft/server/level/DistanceManager.getChunkHolderManager()Lca/spottedleaf/moonrise/patches/chunk_system/scheduling/ChunkHolderManager;` — 클래스 없음

```
0: aload_0
1: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
4: invokevirtual #709                // Method net/minecraft/server/level/ServerLevel.getChunkSource:()Lnet/minecraft/server/level/ServerChunkCache;
7: getfield      #989                // Field net/minecraft/server/level/ServerChunkCache.chunkMap:Lnet/minecraft/server/level/ChunkMap;
10: getfield      #1145               // Field net/minecraft/server/level/ChunkMap.distanceManager:Lnet/minecraft/server/level/ChunkMap$ChunkDistanceManager;
13: astore_3
14: aload_3
15: invokevirtual #1176               // Method net/minecraft/server/level/DistanceManager.getChunkHolderManager:()Lca/spottedleaf/moonrise/patches/chunk_system/scheduling/ChunkHolderManager;
18: iload_1
19: iload_2
20: invokevirtual #1180               // Method ca/spottedleaf/moonrise/patches/chunk_system/scheduling/ChunkHolderManager.getPluginChunkTickets:(II)Ljava/util/Collection;
23: areturn
```

## getRaid(I)Lorg/bukkit/Raid;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getRaids()Lnet/minecraft/world/entity/raid/Raids;` — 없음

```
0: aload_0
1: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
4: invokevirtual #3552               // Method net/minecraft/server/level/ServerLevel.getRaids:()Lnet/minecraft/world/entity/raid/Raids;
7: getfield      #3576               // Field net/minecraft/world/entity/raid/Raids.raidMap:Ljava/util/Map;
10: iload_1
11: invokestatic  #668                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
14: invokeinterface #3052,  2         // InterfaceMethod java/util/Map.get:(Ljava/lang/Object;)Ljava/lang/Object;
19: checkcast     #3560               // class net/minecraft/world/entity/raid/Raid
22: astore_2
23: aload_2
24: ifnull        38
27: new           #3562               // class org/bukkit/craftbukkit/CraftRaid
30: dup
31: aload_2
32: invokespecial #3565               // Method org/bukkit/craftbukkit/CraftRaid."<init>":(Lnet/minecraft/world/entity/raid/Raid;)V
35: goto          39
38: aconst_null
39: areturn
```

## getRaids()Ljava/util/List;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getRaids()Lnet/minecraft/world/entity/raid/Raids;` — 없음

```
0: aload_0
1: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
4: invokevirtual #3552               // Method net/minecraft/server/level/ServerLevel.getRaids:()Lnet/minecraft/world/entity/raid/Raids;
7: astore_1
8: aload_1
9: getfield      #3576               // Field net/minecraft/world/entity/raid/Raids.raidMap:Ljava/util/Map;
12: invokeinterface #1593,  1         // InterfaceMethod java/util/Map.values:()Ljava/util/Collection;
17: invokeinterface #3580,  1         // InterfaceMethod java/util/Collection.stream:()Ljava/util/stream/Stream;
22: invokedynamic #3584,  0           // InvokeDynamic #26:apply:()Ljava/util/function/Function;
27: invokeinterface #396,  2          // InterfaceMethod java/util/stream/Stream.map:(Ljava/util/function/Function;)Ljava/util/stream/Stream;
32: invokestatic  #3224               // Method java/util/stream/Collectors.toList:()Ljava/util/stream/Collector;
35: invokeinterface #1107,  2         // InterfaceMethod java/util/stream/Stream.collect:(Ljava/util/stream/Collector;)Ljava/lang/Object;
40: checkcast     #285                // class java/util/List
43: areturn
```

## getSpawnLimit(Lorg/bukkit/entity/SpawnCategory;)I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #2742               // String SpawnCategory cannot be null
12: invokestatic  #606                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: invokestatic  #516                // Method org/bukkit/craftbukkit/util/CraftSpawnCategory.isValidForLimits:(Lorg/bukkit/entity/SpawnCategory;)Z
19: ldc_w         #2744               // String SpawnCategory.%s are not supported
22: aload_1
23: invokestatic  #2083               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;)V
26: aload_0
27: aload_1
28: invokevirtual #2810               // Method getSpawnLimitUnsafe:(Lorg/bukkit/entity/SpawnCategory;)I
31: ireturn
```

## getStructures(II)Ljava/util/Collection;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iload_1
2: iload_2
3: invokedynamic #3606,  0           // InvokeDynamic #27:test:()Ljava/util/function/Predicate;
8: invokevirtual #3609               // Method getStructures:(IILjava/util/function/Predicate;)Ljava/util/List;
11: areturn
```

## getStructures(IILorg/bukkit/generator/structure/Structure;)Ljava/util/Collection;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/core/Registry.getKey(Ljava/lang/Object;)Lnet/minecraft/resources/ResourceLocation;` — 구현

```
0: aload_3
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #3613               // String Structure cannot be null
12: invokestatic  #606                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: getstatic     #3618               // Field net/minecraft/core/registries/Registries.STRUCTURE:Lnet/minecraft/resources/ResourceKey;
18: invokestatic  #3624               // Method org/bukkit/craftbukkit/CraftRegistry.getMinecraftRegistry:(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/core/Registry;
21: astore        4
23: aload         4
25: aload_3
26: invokestatic  #432                // Method org/bukkit/craftbukkit/generator/structure/CraftStructure.bukkitToMinecraft:(Lorg/bukkit/generator/structure/Structure;)Lnet/minecraft/world/level/levelgen/structure/Structure;
29: invokeinterface #3629,  2         // InterfaceMethod net/minecraft/core/Registry.getKey:(Ljava/lang/Object;)Lnet/minecraft/resources/ResourceLocation;
34: astore        5
36: aload_0
37: iload_1
38: iload_2
39: aload         4
41: aload         5
43: invokedynamic #3637,  0           // InvokeDynamic #28:test:(Lnet/minecraft/core/Registry;Lnet/minecraft/resources/ResourceLocation;)Ljava/util/function/Predicate;
48: invokevirtual #3609               // Method getStructures:(IILjava/util/function/Predicate;)Ljava/util/List;
51: areturn
```

## getTickableTileEntityCount()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
4: getfield      #308                // Field net/minecraft/world/level/Level.blockEntityTickers:Ljava/util/List;
7: invokeinterface #309,  1          // InterfaceMethod java/util/List.size:()I
12: ireturn
```

## getTicksPerAmbientSpawns()J

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2738               // Field org/bukkit/entity/SpawnCategory.AMBIENT:Lorg/bukkit/entity/SpawnCategory;
4: invokevirtual #2705               // Method getTicksPerSpawns:(Lorg/bukkit/entity/SpawnCategory;)J
7: lreturn
```

## getTicksPerAnimalSpawns()J

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2701               // Field org/bukkit/entity/SpawnCategory.ANIMAL:Lorg/bukkit/entity/SpawnCategory;
4: invokevirtual #2705               // Method getTicksPerSpawns:(Lorg/bukkit/entity/SpawnCategory;)J
7: lreturn
```

## getTicksPerMonsterSpawns()J

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2714               // Field org/bukkit/entity/SpawnCategory.MONSTER:Lorg/bukkit/entity/SpawnCategory;
4: invokevirtual #2705               // Method getTicksPerSpawns:(Lorg/bukkit/entity/SpawnCategory;)J
7: lreturn
```

## getTicksPerSpawns(Lorg/bukkit/entity/SpawnCategory;)J

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #2742               // String SpawnCategory cannot be null
12: invokestatic  #606                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: invokestatic  #516                // Method org/bukkit/craftbukkit/util/CraftSpawnCategory.isValidForLimits:(Lorg/bukkit/entity/SpawnCategory;)Z
19: ldc_w         #2744               // String SpawnCategory.%s are not supported
22: aload_1
23: invokestatic  #2083               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;)V
26: aload_0
27: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
30: getfield      #2748               // Field net/minecraft/world/level/Level.ticksPerSpawnCategory:Lit/unimi/dsi/fastutil/objects/Object2LongOpenHashMap;
33: aload_1
34: invokevirtual #2759               // Method it/unimi/dsi/fastutil/objects/Object2LongOpenHashMap.getLong:(Ljava/lang/Object;)J
37: lreturn
```

## getTicksPerWaterAmbientSpawns()J

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2726               // Field org/bukkit/entity/SpawnCategory.WATER_AMBIENT:Lorg/bukkit/entity/SpawnCategory;
4: invokevirtual #2705               // Method getTicksPerSpawns:(Lorg/bukkit/entity/SpawnCategory;)J
7: lreturn
```

## getTicksPerWaterSpawns()J

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2720               // Field org/bukkit/entity/SpawnCategory.WATER_ANIMAL:Lorg/bukkit/entity/SpawnCategory;
4: invokevirtual #2705               // Method getTicksPerSpawns:(Lorg/bukkit/entity/SpawnCategory;)J
7: lreturn
```

## getTicksPerWaterUndergroundCreatureSpawns()J

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2732               // Field org/bukkit/entity/SpawnCategory.WATER_UNDERGROUND_CREATURE:Lorg/bukkit/entity/SpawnCategory;
4: invokevirtual #2705               // Method getTicksPerSpawns:(Lorg/bukkit/entity/SpawnCategory;)J
7: lreturn
```

## getTileEntityCount()I

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ChunkHolder.getTickingChunk()Lnet/minecraft/world/level/chunk/LevelChunk;` — 구현

```
0: iconst_0
1: istore_1
2: aload_0
3: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
6: invokestatic  #283                // Method ca/spottedleaf/moonrise/common/util/ChunkSystem.getVisibleChunkHolders:(Lnet/minecraft/server/level/ServerLevel;)Ljava/util/List;
9: invokeinterface #286,  1          // InterfaceMethod java/util/List.iterator:()Ljava/util/Iterator;
14: astore_2
15: aload_2
16: invokeinterface #264,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
21: ifeq          64
24: aload_2
25: invokeinterface #268,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
30: checkcast     #55                 // class net/minecraft/server/level/ChunkHolder
33: astore_3
34: aload_3
35: invokevirtual #290                // Method net/minecraft/server/level/ChunkHolder.getTickingChunk:()Lnet/minecraft/world/level/chunk/LevelChunk;
38: astore        4
40: aload         4
42: ifnonnull     48
45: goto          15
48: iload_1
49: aload         4
51: getfield      #297                // Field net/minecraft/world/level/chunk/ChunkAccess.blockEntities:Ljava/util/Map;
54: invokeinterface #300,  1          // InterfaceMethod java/util/Map.size:()I
59: iadd
60: istore_1
61: goto          15
64: iload_1
65: ireturn
```

## getVoidDamageAmount()F

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #228                // Field voidDamageAmount:F
4: freturn
```

## getVoidDamageMinBuildHeightOffset()D

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #234                // Field voidDamageMinBuildHeightOffset:D
4: dreturn
```

## getWaterAmbientSpawnLimit()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2726               // Field org/bukkit/entity/SpawnCategory.WATER_AMBIENT:Lorg/bukkit/entity/SpawnCategory;
4: invokevirtual #2795               // Method getSpawnLimit:(Lorg/bukkit/entity/SpawnCategory;)I
7: ireturn
```

## getWaterAnimalSpawnLimit()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2720               // Field org/bukkit/entity/SpawnCategory.WATER_ANIMAL:Lorg/bukkit/entity/SpawnCategory;
4: invokevirtual #2795               // Method getSpawnLimit:(Lorg/bukkit/entity/SpawnCategory;)I
7: ireturn
```

## getWaterUndergroundCreatureSpawnLimit()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2732               // Field org/bukkit/entity/SpawnCategory.WATER_UNDERGROUND_CREATURE:Lorg/bukkit/entity/SpawnCategory;
4: invokevirtual #2795               // Method getSpawnLimit:(Lorg/bukkit/entity/SpawnCategory;)I
7: ireturn
```

## hasStructureAt(Lio/papermc/paper/math/Position;Lorg/bukkit/generator/structure/Structure;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.structureManager()Lnet/minecraft/world/level/StructureManager;` — 구현
  - `net/minecraft/world/level/StructureManager.getStructureWithPieceAt(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/levelgen/structure/Structure;)Lnet/minecraft/world/level/levelgen/structure/StructureStart;` — 없음
  - `net/minecraft/world/level/levelgen/structure/StructureStart.isValid()Z` — 구현

```
0: aload_0
1: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
4: invokevirtual #420                // Method net/minecraft/server/level/ServerLevel.structureManager:()Lnet/minecraft/world/level/StructureManager;
7: aload_1
8: invokestatic  #426                // Method io/papermc/paper/util/MCUtil.toBlockPos:(Lio/papermc/paper/math/Position;)Lnet/minecraft/core/BlockPos;
11: aload_2
12: invokestatic  #432                // Method org/bukkit/craftbukkit/generator/structure/CraftStructure.bukkitToMinecraft:(Lorg/bukkit/generator/structure/Structure;)Lnet/minecraft/world/level/levelgen/structure/Structure;
15: invokevirtual #438                // Method net/minecraft/world/level/StructureManager.getStructureWithPieceAt:(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/levelgen/structure/Structure;)Lnet/minecraft/world/level/levelgen/structure/StructureStart;
18: invokevirtual #443                // Method net/minecraft/world/level/levelgen/structure/StructureStart.isValid:()Z
21: ireturn
```

## isChunkForceLoaded(II)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getForcedChunks()Lit/unimi/dsi/fastutil/longs/LongSet;` — 없음
  - `net/minecraft/world/level/ChunkPos.asLong(II)J` — 구현

```
0: aload_0
1: invokevirtual #322                // Method getHandle:()Lnet/minecraft/server/level/ServerLevel;
4: invokevirtual #1305               // Method net/minecraft/server/level/ServerLevel.getForcedChunks:()Lit/unimi/dsi/fastutil/longs/LongSet;
7: iload_1
8: iload_2
9: invokestatic  #993                // Method net/minecraft/world/level/ChunkPos.asLong:(II)J
12: invokeinterface #1311,  3         // InterfaceMethod it/unimi/dsi/fastutil/longs/LongSet.contains:(J)Z
17: ireturn
```

## isChunkInUse(II)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iload_1
2: iload_2
3: invokevirtual #945                // Method isChunkLoaded:(II)Z
6: ireturn
```

## isVoidDamageEnabled()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #219                // Field voidDamageEnabled:Z
4: ireturn
```

## loadChunk(II)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iload_1
2: iload_2
3: iconst_1
4: invokevirtual #921                // Method loadChunk:(IIZ)Z
7: pop
8: return
```

## loadChunk(IIZ)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getChunkSource()Lnet/minecraft/server/level/ServerChunkCache;` — 구현
  - `net/minecraft/server/level/ServerChunkCache.getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;` — 구현
  - `net/minecraft/world/level/ChunkPos.<init>(II)V` — 구현
  - `net/minecraft/server/level/ServerChunkCache.addRegionTicket(Lnet/minecraft/server/level/TicketType;Lnet/minecraft/world/level/ChunkPos;ILjava/lang/Object;)V` — 구현

```
0: ldc_w         #1112               // String chunk load
3: invokestatic  #944                // Method org/spigotmc/AsyncCatcher.catchOp:(Ljava/lang/String;)V
6: ldc_w         #1114               // String loading a faraway chunk
9: iload_1
10: iload_2
11: invokestatic  #705                // Method warnUnsafeChunk:(Ljava/lang/String;II)V
14: aload_0
15: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
18: invokevirtual #709                // Method net/minecraft/server/level/ServerLevel.getChunkSource:()Lnet/minecraft/server/level/ServerChunkCache;
21: iload_1
22: iload_2
23: iload_3
24: ifne          36
27: aload_0
28: iload_1
29: iload_2
30: invokevirtual #1116               // Method isChunkGenerated:(II)Z
33: ifeq          42
36: getstatic     #1119               // Field net/minecraft/world/level/chunk/status/ChunkStatus.FULL:Lnet/minecraft/world/level/chunk/status/ChunkStatus;
39: goto          45
42: getstatic     #816                // Field net/minecraft/world/level/chunk/status/ChunkStatus.EMPTY:Lnet/minecraft/world/level/chunk/status/ChunkStatus;
45: iconst_1
46: invokevirtual #1122               // Method net/minecraft/server/level/ServerChunkCache.getChunk:(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;
49: astore        4
51: aload         4
53: instanceof    #809                // class net/minecraft/world/level/chunk/ImposterProtoChunk
56: ifeq          77
59: aload_0
60: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
63: invokevirtual #709                // Method net/minecraft/server/level/ServerLevel.getChunkSource:()Lnet/minecraft/server/level/ServerChunkCache;
66: iload_1
67: iload_2
68: getstatic     #1119               // Field net/minecraft/world/level/chunk/status/ChunkStatus.FULL:Lnet/minecraft/world/level/chunk/status/ChunkStatus;
71: iconst_1
72: invokevirtual #1122               // Method net/minecraft/server/level/ServerChunkCache.getChunk:(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;
75: astore        4
77: aload         4
79: instanceof    #292                // class net/minecraft/world/level/chunk/LevelChunk
82: ifeq          113
85: aload_0
86: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
89: invokevirtual #709                // Method net/minecraft/server/level/ServerLevel.getChunkSource:()Lnet/minecraft/server/level/ServerChunkCache;
92: getstatic     #951                // Field net/minecraft/server/level/TicketType.PLUGIN:Lnet/minecraft/server/level/TicketType;
95: new           #953                // class net/minecraft/world/level/ChunkPos
98: dup
99: iload_1
100: iload_2
101: invokespecial #955                // Method net/minecraft/world/level/ChunkPos."<init>":(II)V
104: iconst_0
105: getstatic     #961                // Field net/minecraft/util/Unit.INSTANCE:Lnet/minecraft/util/Unit;
108: invokevirtual #1125               // Method net/minecraft/server/level/ServerChunkCache.addRegionTicket:(Lnet/minecraft/server/level/TicketType;Lnet/minecraft/world/level/ChunkPos;ILjava/lang/Object;)V
111: iconst_1
112: ireturn
113: iconst_0
114: ireturn
```

## loadChunk(Lorg/bukkit/Chunk;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1127               // String null chunk
12: invokestatic  #606                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: aload_1
17: invokeinterface #926,  1          // InterfaceMethod org/bukkit/Chunk.getX:()I
22: aload_1
23: invokeinterface #927,  1          // InterfaceMethod org/bukkit/Chunk.getZ:()I
28: invokevirtual #1130               // Method loadChunk:(II)V
31: return
```

## locateNearestBiome(Lorg/bukkit/Location;III[Lorg/bukkit/block/Biome;)Lorg/bukkit/util/BiomeSearchResult;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/core/BlockPos.containing(DDD)Lnet/minecraft/core/BlockPos;` — 구현
  - `net/minecraft/server/level/ServerLevel.getChunkSource()Lnet/minecraft/server/level/ServerChunkCache;` — 구현
  - `net/minecraft/server/level/ServerChunkCache.randomState()Lnet/minecraft/world/level/levelgen/RandomState;` — 구현
  - `net/minecraft/world/level/levelgen/RandomState.sampler()Lnet/minecraft/world/level/biome/Climate$Sampler;` — 없음
  - `net/minecraft/server/level/ServerChunkCache.getGenerator()Lnet/minecraft/world/level/chunk/ChunkGenerator;` — 구현
  - `net/minecraft/world/level/chunk/ChunkGenerator.getBiomeSource()Lnet/minecraft/world/level/biome/BiomeSource;` — 던짐
  - `net/minecraft/world/level/biome/BiomeSource.findClosestBiome3d(Lnet/minecraft/core/BlockPos;IIILjava/util/function/Predicate;Lnet/minecraft/world/level/biome/Climate$Sampler;Lnet/minecraft/world/level/LevelReader;)Lcom/mojang/datafixers/util/Pair;` — 없음
  - `net/minecraft/core/BlockPos.getX()I` — 구현
  - `net/minecraft/core/BlockPos.getY()I` — 구현
  - `net/minecraft/core/BlockPos.getZ()I` — 구현

```
0: aload_1
1: invokevirtual #1358               // Method org/bukkit/Location.getX:()D
4: aload_1
5: invokevirtual #1361               // Method org/bukkit/Location.getY:()D
8: aload_1
9: invokevirtual #1363               // Method org/bukkit/Location.getZ:()D
12: invokestatic  #3389               // Method net/minecraft/core/BlockPos.containing:(DDD)Lnet/minecraft/core/BlockPos;
15: astore        6
17: new           #1324               // class java/util/HashSet
20: dup
21: invokespecial #1325               // Method java/util/HashSet."<init>":()V
24: astore        7
26: aload         5
28: astore        8
30: aload         8
32: arraylength
33: istore        9
35: iconst_0
36: istore        10
38: iload         10
40: iload         9
42: if_icmpge     71
45: aload         8
47: iload         10
49: aaload
50: astore        11
52: aload         7
54: aload         11
56: invokestatic  #3513               // Method org/bukkit/craftbukkit/block/CraftBiome.bukkitToMinecraftHolder:(Lorg/bukkit/block/Biome;)Lnet/minecraft/core/Holder;
59: invokeinterface #1334,  2         // InterfaceMethod java/util/Set.add:(Ljava/lang/Object;)Z
64: pop
65: iinc          10, 1
68: goto          38
71: aload_0
72: invokevirtual #322                // Method getHandle:()Lnet/minecraft/server/level/ServerLevel;
75: invokevirtual #709                // Method net/minecraft/server/level/ServerLevel.getChunkSource:()Lnet/minecraft/server/level/ServerChunkCache;
78: invokevirtual #353                // Method net/minecraft/server/level/ServerChunkCache.randomState:()Lnet/minecraft/world/level/levelgen/RandomState;
81: invokevirtual #359                // Method net/minecraft/world/level/levelgen/RandomState.sampler:()Lnet/minecraft/world/level/biome/Climate$Sampler;
84: astore        8
86: aload_0
87: invokevirtual #322                // Method getHandle:()Lnet/minecraft/server/level/ServerLevel;
90: invokevirtual #709                // Method net/minecraft/server/level/ServerLevel.getChunkSource:()Lnet/minecraft/server/level/ServerChunkCache;
93: invokevirtual #330                // Method net/minecraft/server/level/ServerChunkCache.getGenerator:()Lnet/minecraft/world/level/chunk/ChunkGenerator;
96: invokevirtual #341                // Method net/minecraft/world/level/chunk/ChunkGenerator.getBiomeSource:()Lnet/minecraft/world/level/biome/BiomeSource;
99: aload         6
101: iload_2
102: iload_3
103: iload         4
105: aload         7
107: dup
108: invokestatic  #825                // Method java/util/Objects.requireNonNull:(Ljava/lang/Object;)Ljava/lang/Object;
111: pop
112: invokedynamic #3521,  0           // InvokeDynamic #25:test:(Ljava/util/Set;)Ljava/util/function/Predicate;
117: aload         8
119: aload_0
120: invokevirtual #322                // Method getHandle:()Lnet/minecraft/server/level/ServerLevel;
123: invokevirtual #3525               // Method net/minecraft/world/level/biome/BiomeSource.findClosestBiome3d:(Lnet/minecraft/core/BlockPos;IIILjava/util/function/Predicate;Lnet/minecraft/world/level/biome/Climate$Sampler;Lnet/minecraft/world/level/LevelReader;)Lcom/mojang/datafixers/util/Pair;
126: astore        9
128: aload         9
130: ifnonnull     135
133: aconst_null
134: areturn
135: new           #3527               // class org/bukkit/craftbukkit/util/CraftBiomeSearchResult
138: dup
139: aload         9
141: invokevirtual #3403               // Method com/mojang/datafixers/util/Pair.getSecond:()Ljava/lang/Object;
144: checkcast     #1943               // class net/minecraft/core/Holder
147: invokestatic  #377                // Method org/bukkit/craftbukkit/block/CraftBiome.minecraftHolderToBukkit:(Lnet/minecraft/core/Holder;)Lorg/bukkit/block/Biome;
150: new           #608                // class org/bukkit/Location
153: dup
154: aload_0
155: aload         9
157: invokevirtual #3412               // Method com/mojang/datafixers/util/Pair.getFirst:()Ljava/lang/Object;
160: checkcast     #566                // class net/minecraft/core/BlockPos
163: invokevirtual #3528               // Method net/minecraft/core/BlockPos.getX:()I
166: i2d
167: aload         9
169: invokevirtual #3412               // Method com/mojang/datafixers/util/Pair.getFirst:()Ljava/lang/Object;
172: checkcast     #566                // class net/minecraft/core/BlockPos
175: invokevirtual #3529               // Method net/minecraft/core/BlockPos.getY:()I
... (생략)
```

## locateNearestBiome(Lorg/bukkit/Location;I[Lorg/bukkit/block/Biome;)Lorg/bukkit/util/BiomeSearchResult;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: iload_2
3: bipush        32
5: bipush        64
7: aload_3
8: invokevirtual #3507               // Method locateNearestBiome:(Lorg/bukkit/Location;III[Lorg/bukkit/block/Biome;)Lorg/bukkit/util/BiomeSearchResult;
11: areturn
```

## locateNearestRaid(Lorg/bukkit/Location;I)Lorg/bukkit/Raid;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getRaids()Lnet/minecraft/world/entity/raid/Raids;` — 없음
  - `net/minecraft/world/entity/raid/Raids.getNearbyRaid(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/entity/raid/Raid;` — 클래스 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1352               // String Location cannot be null
12: invokestatic  #606                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: iload_2
16: iflt          23
19: iconst_1
20: goto          24
23: iconst_0
24: ldc_w         #3545               // String Radius value (%s) cannot be negative
27: iload_2
28: invokestatic  #3548               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;I)V
31: aload_0
32: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
35: invokevirtual #3552               // Method net/minecraft/server/level/ServerLevel.getRaids:()Lnet/minecraft/world/entity/raid/Raids;
38: astore_3
39: aload_3
40: aload_1
41: invokestatic  #2429               // Method org/bukkit/craftbukkit/util/CraftLocation.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
44: iload_2
45: iload_2
46: imul
47: invokevirtual #3558               // Method net/minecraft/world/entity/raid/Raids.getNearbyRaid:(Lnet/minecraft/core/BlockPos;I)Lnet/minecraft/world/entity/raid/Raid;
50: astore        4
52: aload         4
54: ifnonnull     61
57: aconst_null
58: goto          70
61: new           #3562               // class org/bukkit/craftbukkit/CraftRaid
64: dup
65: aload         4
67: invokespecial #3565               // Method org/bukkit/craftbukkit/CraftRaid."<init>":(Lnet/minecraft/world/entity/raid/Raid;)V
70: areturn
```

## locateNearestStructure(Lorg/bukkit/Location;Lorg/bukkit/StructureType;IZ)Lorg/bukkit/Location;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aconst_null
1: astore        5
3: getstatic     #3242               // Field org/bukkit/StructureType.MINESHAFT:Lorg/bukkit/StructureType;
6: aload_2
7: if_acmpne     26
10: aload_0
11: aload_1
12: getstatic     #3247               // Field org/bukkit/generator/structure/StructureType.MINESHAFT:Lorg/bukkit/generator/structure/StructureType;
15: iload_3
16: iload         4
18: invokevirtual #3250               // Method locateNearestStructure:(Lorg/bukkit/Location;Lorg/bukkit/generator/structure/StructureType;IZ)Lorg/bukkit/util/StructureSearchResult;
21: astore        5
23: goto          429
26: getstatic     #3255               // Field org/bukkit/StructureType.VILLAGE:Lorg/bukkit/StructureType;
29: aload_2
30: if_acmpne     64
33: aload_0
34: aload_1
35: getstatic     #3260               // Field org/bukkit/generator/structure/Structure.VILLAGE_DESERT:Lorg/bukkit/generator/structure/Structure;
38: getstatic     #3263               // Field org/bukkit/generator/structure/Structure.VILLAGE_PLAINS:Lorg/bukkit/generator/structure/Structure;
41: getstatic     #3266               // Field org/bukkit/generator/structure/Structure.VILLAGE_SAVANNA:Lorg/bukkit/generator/structure/Structure;
44: getstatic     #3269               // Field org/bukkit/generator/structure/Structure.VILLAGE_SNOWY:Lorg/bukkit/generator/structure/Structure;
47: getstatic     #3272               // Field org/bukkit/generator/structure/Structure.VILLAGE_TAIGA:Lorg/bukkit/generator/structure/Structure;
50: invokestatic  #3275               // InterfaceMethod java/util/List.of:(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/List;
53: iload_3
54: iload         4
56: invokevirtual #3278               // Method locateNearestStructure:(Lorg/bukkit/Location;Ljava/util/List;IZ)Lorg/bukkit/util/StructureSearchResult;
59: astore        5
61: goto          429
64: getstatic     #3281               // Field org/bukkit/StructureType.NETHER_FORTRESS:Lorg/bukkit/StructureType;
67: aload_2
68: if_acmpne     87
71: aload_0
72: aload_1
73: getstatic     #3284               // Field org/bukkit/generator/structure/StructureType.FORTRESS:Lorg/bukkit/generator/structure/StructureType;
76: iload_3
77: iload         4
79: invokevirtual #3250               // Method locateNearestStructure:(Lorg/bukkit/Location;Lorg/bukkit/generator/structure/StructureType;IZ)Lorg/bukkit/util/StructureSearchResult;
82: astore        5
84: goto          429
87: getstatic     #3287               // Field org/bukkit/StructureType.STRONGHOLD:Lorg/bukkit/StructureType;
90: aload_2
91: if_acmpne     110
94: aload_0
95: aload_1
96: getstatic     #3289               // Field org/bukkit/generator/structure/StructureType.STRONGHOLD:Lorg/bukkit/generator/structure/StructureType;
99: iload_3
100: iload         4
102: invokevirtual #3250               // Method locateNearestStructure:(Lorg/bukkit/Location;Lorg/bukkit/generator/structure/StructureType;IZ)Lorg/bukkit/util/StructureSearchResult;
105: astore        5
107: goto          429
110: getstatic     #3292               // Field org/bukkit/StructureType.JUNGLE_PYRAMID:Lorg/bukkit/StructureType;
113: aload_2
114: if_acmpne     133
117: aload_0
118: aload_1
119: getstatic     #3295               // Field org/bukkit/generator/structure/StructureType.JUNGLE_TEMPLE:Lorg/bukkit/generator/structure/StructureType;
122: iload_3
123: iload         4
125: invokevirtual #3250               // Method locateNearestStructure:(Lorg/bukkit/Location;Lorg/bukkit/generator/structure/StructureType;IZ)Lorg/bukkit/util/StructureSearchResult;
128: astore        5
130: goto          429
133: getstatic     #3298               // Field org/bukkit/StructureType.OCEAN_RUIN:Lorg/bukkit/StructureType;
136: aload_2
137: if_acmpne     156
140: aload_0
141: aload_1
142: getstatic     #3300               // Field org/bukkit/generator/structure/StructureType.OCEAN_RUIN:Lorg/bukkit/generator/structure/StructureType;
145: iload_3
146: iload         4
148: invokevirtual #3250               // Method locateNearestStructure:(Lorg/bukkit/Location;Lorg/bukkit/generator/structure/StructureType;IZ)Lorg/bukkit/util/StructureSearchResult;
151: astore        5
153: goto          429
156: getstatic     #3303               // Field org/bukkit/StructureType.DESERT_PYRAMID:Lorg/bukkit/StructureType;
159: aload_2
160: if_acmpne     179
163: aload_0
164: aload_1
165: getstatic     #3305               // Field org/bukkit/generator/structure/StructureType.DESERT_PYRAMID:Lorg/bukkit/generator/structure/StructureType;
168: iload_3
... (생략)
```

## locateNearestStructure(Lorg/bukkit/Location;Lorg/bukkit/generator/structure/Structure;IZ)Lorg/bukkit/util/StructureSearchResult;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: aload_2
3: invokestatic  #3384               // InterfaceMethod java/util/List.of:(Ljava/lang/Object;)Ljava/util/List;
6: iload_3
7: iload         4
9: invokevirtual #3278               // Method locateNearestStructure:(Lorg/bukkit/Location;Ljava/util/List;IZ)Lorg/bukkit/util/StructureSearchResult;
12: areturn
```

## locateNearestStructure(Lorg/bukkit/Location;Lorg/bukkit/generator/structure/StructureType;IZ)Lorg/bukkit/util/StructureSearchResult;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: new           #463                // class java/util/ArrayList
3: dup
4: invokespecial #464                // Method java/util/ArrayList."<init>":()V
7: astore        5
9: getstatic     #3374               // Field org/bukkit/Registry.STRUCTURE:Lorg/bukkit/Registry;
12: invokeinterface #3375,  1         // InterfaceMethod org/bukkit/Registry.iterator:()Ljava/util/Iterator;
17: astore        6
19: aload         6
21: invokeinterface #264,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
26: ifeq          63
29: aload         6
31: invokeinterface #268,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
36: checkcast     #3257               // class org/bukkit/generator/structure/Structure
39: astore        7
41: aload         7
43: invokevirtual #3379               // Method org/bukkit/generator/structure/Structure.getStructureType:()Lorg/bukkit/generator/structure/StructureType;
46: aload_2
47: if_acmpne     60
50: aload         5
52: aload         7
54: invokeinterface #1293,  2         // InterfaceMethod java/util/List.add:(Ljava/lang/Object;)Z
59: pop
60: goto          19
63: aload_0
64: aload_1
65: aload         5
67: iload_3
68: iload         4
70: invokevirtual #3278               // Method locateNearestStructure:(Lorg/bukkit/Location;Ljava/util/List;IZ)Lorg/bukkit/util/StructureSearchResult;
73: areturn
```

## playNote(Lorg/bukkit/Location;Lorg/bukkit/Instrument;Lorg/bukkit/Note;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: aload_2
3: invokevirtual #2825               // Method org/bukkit/Instrument.getSound:()Lorg/bukkit/Sound;
6: getstatic     #2831               // Field org/bukkit/SoundCategory.RECORDS:Lorg/bukkit/SoundCategory;
9: ldc_w         #2832               // float 3.0f
12: aload_3
13: invokevirtual #2835               // Method org/bukkit/Note.getPitch:()F
16: invokevirtual #2839               // Method playSound:(Lorg/bukkit/Location;Lorg/bukkit/Sound;Lorg/bukkit/SoundCategory;FF)V
19: return
```

## regenerateChunk(II)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: ldc_w         #978                // String chunk regenerate
3: invokestatic  #944                // Method org/spigotmc/AsyncCatcher.catchOp:(Ljava/lang/String;)V
6: new           #980                // class java/lang/UnsupportedOperationException
9: dup
10: ldc_w         #982                // String Not supported in this Minecraft version! Unless you can fix it, this is not a bug :)
13: invokespecial #984                // Method java/lang/UnsupportedOperationException."<init>":(Ljava/lang/String;)V
16: athrow
```

## removePluginChunkTicket(IILorg/bukkit/plugin/Plugin;)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getChunkSource()Lnet/minecraft/server/level/ServerChunkCache;` — 구현
  - `net/minecraft/world/level/ChunkPos.<init>(II)V` — 구현
  - `net/minecraft/server/level/DistanceManager.removeRegionTicketAtDistance(Lnet/minecraft/server/level/TicketType;Lnet/minecraft/world/level/ChunkPos;ILjava/lang/Object;)Z` — 클래스 없음

```
0: aload_3
1: ldc_w         #1136               // String null plugin
4: invokestatic  #1161               // Method com/google/common/base/Preconditions.checkNotNull:(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
7: pop
8: aload_0
9: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
12: invokevirtual #709                // Method net/minecraft/server/level/ServerLevel.getChunkSource:()Lnet/minecraft/server/level/ServerChunkCache;
15: getfield      #989                // Field net/minecraft/server/level/ServerChunkCache.chunkMap:Lnet/minecraft/server/level/ChunkMap;
18: getfield      #1145               // Field net/minecraft/server/level/ChunkMap.distanceManager:Lnet/minecraft/server/level/ChunkMap$ChunkDistanceManager;
21: astore        4
23: aload         4
25: getstatic     #1148               // Field net/minecraft/server/level/TicketType.PLUGIN_TICKET:Lnet/minecraft/server/level/TicketType;
28: new           #953                // class net/minecraft/world/level/ChunkPos
31: dup
32: iload_1
33: iload_2
34: invokespecial #955                // Method net/minecraft/world/level/ChunkPos."<init>":(II)V
37: iconst_2
38: aload_3
39: invokevirtual #1164               // Method net/minecraft/server/level/DistanceManager.removeRegionTicketAtDistance:(Lnet/minecraft/server/level/TicketType;Lnet/minecraft/world/level/ChunkPos;ILjava/lang/Object;)Z
42: ireturn
```

## removePluginChunkTickets(Lorg/bukkit/plugin/Plugin;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getChunkSource()Lnet/minecraft/server/level/ServerChunkCache;` — 구현
  - `net/minecraft/server/level/DistanceManager.removeAllTicketsFor(Lnet/minecraft/server/level/TicketType;ILjava/lang/Object;)V` — 클래스 없음

```
0: aload_1
1: ldc_w         #1136               // String null plugin
4: invokestatic  #1161               // Method com/google/common/base/Preconditions.checkNotNull:(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
7: pop
8: aload_0
9: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
12: invokevirtual #709                // Method net/minecraft/server/level/ServerLevel.getChunkSource:()Lnet/minecraft/server/level/ServerChunkCache;
15: getfield      #989                // Field net/minecraft/server/level/ServerChunkCache.chunkMap:Lnet/minecraft/server/level/ChunkMap;
18: getfield      #1145               // Field net/minecraft/server/level/ChunkMap.distanceManager:Lnet/minecraft/server/level/ChunkMap$ChunkDistanceManager;
21: astore_2
22: aload_2
23: getstatic     #1148               // Field net/minecraft/server/level/TicketType.PLUGIN_TICKET:Lnet/minecraft/server/level/TicketType;
26: bipush        31
28: aload_1
29: invokevirtual #1170               // Method net/minecraft/server/level/DistanceManager.removeAllTicketsFor:(Lnet/minecraft/server/level/TicketType;ILjava/lang/Object;)V
32: return
```

## sendGameEvent(Lorg/bukkit/entity/Entity;Lorg/bukkit/GameEvent;Lorg/bukkit/util/Vector;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/core/DefaultedRegistry.getHolder(Lnet/minecraft/resources/ResourceLocation;)Ljava/util/Optional;` — 없음
  - `net/minecraft/server/level/ServerLevel.gameEvent(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/Holder;Lnet/minecraft/core/BlockPos;)V` — 없음

```
0: aload_0
1: invokevirtual #322                // Method getHandle:()Lnet/minecraft/server/level/ServerLevel;
4: aload_1
5: ifnull        18
8: aload_1
9: checkcast     #1803               // class org/bukkit/craftbukkit/entity/CraftEntity
12: invokevirtual #1806               // Method org/bukkit/craftbukkit/entity/CraftEntity.getHandle:()Lnet/minecraft/world/entity/Entity;
15: goto          19
18: aconst_null
19: getstatic     #3478               // Field net/minecraft/core/registries/BuiltInRegistries.GAME_EVENT:Lnet/minecraft/core/DefaultedRegistry;
22: aload_2
23: invokevirtual #3480               // Method org/bukkit/GameEvent.getKey:()Lorg/bukkit/NamespacedKey;
26: invokestatic  #3484               // Method org/bukkit/craftbukkit/util/CraftNamespacedKey.toMinecraft:(Lorg/bukkit/NamespacedKey;)Lnet/minecraft/resources/ResourceLocation;
29: invokeinterface #3488,  2         // InterfaceMethod net/minecraft/core/DefaultedRegistry.getHolder:(Lnet/minecraft/resources/ResourceLocation;)Ljava/util/Optional;
34: invokevirtual #3491               // Method java/util/Optional.orElseThrow:()Ljava/lang/Object;
37: checkcast     #1943               // class net/minecraft/core/Holder
40: aload_3
41: invokestatic  #3496               // Method org/bukkit/craftbukkit/util/CraftVector.toBlockPos:(Lorg/bukkit/util/Vector;)Lnet/minecraft/core/BlockPos;
44: invokevirtual #3500               // Method net/minecraft/server/level/ServerLevel.gameEvent:(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/Holder;Lnet/minecraft/core/BlockPos;)V
47: return
```

## setAmbientSpawnLimit(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2738               // Field org/bukkit/entity/SpawnCategory.AMBIENT:Lorg/bukkit/entity/SpawnCategory;
4: iload_1
5: invokevirtual #546                // Method setSpawnLimit:(Lorg/bukkit/entity/SpawnCategory;I)V
8: return
```

## setAnimalSpawnLimit(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2701               // Field org/bukkit/entity/SpawnCategory.ANIMAL:Lorg/bukkit/entity/SpawnCategory;
4: iload_1
5: invokevirtual #546                // Method setSpawnLimit:(Lorg/bukkit/entity/SpawnCategory;I)V
8: return
```

## setChunkForceLoaded(IIZ)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.setChunkForced(IIZ)Z` — 없음

```
0: ldc_w         #1315               // String forceloading a faraway chunk
3: iload_1
4: iload_2
5: invokestatic  #705                // Method warnUnsafeChunk:(Ljava/lang/String;II)V
8: aload_0
9: invokevirtual #322                // Method getHandle:()Lnet/minecraft/server/level/ServerLevel;
12: iload_1
13: iload_2
14: iload_3
15: invokevirtual #1318               // Method net/minecraft/server/level/ServerLevel.setChunkForced:(IIZ)Z
18: pop
19: return
```

## setHardcore(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
4: getfield      #1644               // Field net/minecraft/server/level/ServerLevel.serverLevelData:Lnet/minecraft/world/level/storage/PrimaryLevelData;
7: getfield      #2692               // Field net/minecraft/world/level/storage/PrimaryLevelData.settings:Lnet/minecraft/world/level/LevelSettings;
10: iload_1
11: putfield      #2697               // Field net/minecraft/world/level/LevelSettings.hardcore:Z
14: return
```

## setMonsterSpawnLimit(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2714               // Field org/bukkit/entity/SpawnCategory.MONSTER:Lorg/bukkit/entity/SpawnCategory;
4: iload_1
5: invokevirtual #546                // Method setSpawnLimit:(Lorg/bukkit/entity/SpawnCategory;I)V
8: return
```

## setPVP(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
4: iload_1
5: putfield      #2365               // Field net/minecraft/world/level/Level.pvpMode:Z
8: return
```

## setSpawnFlags(ZZ)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.setSpawnSettings(ZZ)V` — 없음

```
0: aload_0
1: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
4: iload_1
5: iload_2
6: invokevirtual #2512               // Method net/minecraft/server/level/ServerLevel.setSpawnSettings:(ZZ)V
9: return
```

## setSpawnLimit(Lorg/bukkit/entity/SpawnCategory;I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #2742               // String SpawnCategory cannot be null
12: invokestatic  #606                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: invokestatic  #516                // Method org/bukkit/craftbukkit/util/CraftSpawnCategory.isValidForLimits:(Lorg/bukkit/entity/SpawnCategory;)Z
19: ldc_w         #2744               // String SpawnCategory.%s are not supported
22: aload_1
23: invokestatic  #2083               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;)V
26: aload_0
27: getfield      #478                // Field spawnCategoryLimit:Lit/unimi/dsi/fastutil/objects/Object2IntOpenHashMap;
30: aload_1
31: iload_2
32: invokevirtual #2817               // Method it/unimi/dsi/fastutil/objects/Object2IntOpenHashMap.put:(Ljava/lang/Object;I)I
35: pop
36: return
```

## setTicksPerAmbientSpawns(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2738               // Field org/bukkit/entity/SpawnCategory.AMBIENT:Lorg/bukkit/entity/SpawnCategory;
4: iload_1
5: invokevirtual #2709               // Method setTicksPerSpawns:(Lorg/bukkit/entity/SpawnCategory;I)V
8: return
```

## setTicksPerAnimalSpawns(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2701               // Field org/bukkit/entity/SpawnCategory.ANIMAL:Lorg/bukkit/entity/SpawnCategory;
4: iload_1
5: invokevirtual #2709               // Method setTicksPerSpawns:(Lorg/bukkit/entity/SpawnCategory;I)V
8: return
```

## setTicksPerMonsterSpawns(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2714               // Field org/bukkit/entity/SpawnCategory.MONSTER:Lorg/bukkit/entity/SpawnCategory;
4: iload_1
5: invokevirtual #2709               // Method setTicksPerSpawns:(Lorg/bukkit/entity/SpawnCategory;I)V
8: return
```

## setTicksPerSpawns(Lorg/bukkit/entity/SpawnCategory;I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #2742               // String SpawnCategory cannot be null
12: invokestatic  #606                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: invokestatic  #516                // Method org/bukkit/craftbukkit/util/CraftSpawnCategory.isValidForLimits:(Lorg/bukkit/entity/SpawnCategory;)Z
19: ldc_w         #2744               // String SpawnCategory.%s are not supported
22: aload_1
23: invokestatic  #2083               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;)V
26: aload_0
27: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
30: getfield      #2748               // Field net/minecraft/world/level/Level.ticksPerSpawnCategory:Lit/unimi/dsi/fastutil/objects/Object2LongOpenHashMap;
33: aload_1
34: iload_2
35: i2l
36: invokevirtual #2754               // Method it/unimi/dsi/fastutil/objects/Object2LongOpenHashMap.put:(Ljava/lang/Object;J)J
39: pop2
40: return
```

## setTicksPerWaterAmbientSpawns(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2726               // Field org/bukkit/entity/SpawnCategory.WATER_AMBIENT:Lorg/bukkit/entity/SpawnCategory;
4: iload_1
5: invokevirtual #2709               // Method setTicksPerSpawns:(Lorg/bukkit/entity/SpawnCategory;I)V
8: return
```

## setTicksPerWaterSpawns(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2720               // Field org/bukkit/entity/SpawnCategory.WATER_ANIMAL:Lorg/bukkit/entity/SpawnCategory;
4: iload_1
5: invokevirtual #2709               // Method setTicksPerSpawns:(Lorg/bukkit/entity/SpawnCategory;I)V
8: return
```

## setTicksPerWaterUndergroundCreatureSpawns(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2732               // Field org/bukkit/entity/SpawnCategory.WATER_UNDERGROUND_CREATURE:Lorg/bukkit/entity/SpawnCategory;
4: iload_1
5: invokevirtual #2709               // Method setTicksPerSpawns:(Lorg/bukkit/entity/SpawnCategory;I)V
8: return
```

## setVoidDamageAmount(F)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: fload_1
2: putfield      #228                // Field voidDamageAmount:F
5: return
```

## setVoidDamageEnabled(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iload_1
2: putfield      #219                // Field voidDamageEnabled:Z
5: return
```

## setVoidDamageMinBuildHeightOffset(D)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: dload_1
2: putfield      #234                // Field voidDamageMinBuildHeightOffset:D
5: return
```

## setWaterAmbientSpawnLimit(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2726               // Field org/bukkit/entity/SpawnCategory.WATER_AMBIENT:Lorg/bukkit/entity/SpawnCategory;
4: iload_1
5: invokevirtual #546                // Method setSpawnLimit:(Lorg/bukkit/entity/SpawnCategory;I)V
8: return
```

## setWaterAnimalSpawnLimit(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2720               // Field org/bukkit/entity/SpawnCategory.WATER_ANIMAL:Lorg/bukkit/entity/SpawnCategory;
4: iload_1
5: invokevirtual #546                // Method setSpawnLimit:(Lorg/bukkit/entity/SpawnCategory;I)V
8: return
```

## setWaterUndergroundCreatureSpawnLimit(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getstatic     #2732               // Field org/bukkit/entity/SpawnCategory.WATER_UNDERGROUND_CREATURE:Lorg/bukkit/entity/SpawnCategory;
4: iload_1
5: invokevirtual #546                // Method setSpawnLimit:(Lorg/bukkit/entity/SpawnCategory;I)V
8: return
```

## spawnArrow(Lorg/bukkit/Location;Lorg/bukkit/util/Vector;FF)Lorg/bukkit/entity/Arrow;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: aload_2
3: fload_3
4: fload         4
6: ldc_w         #1426               // class org/bukkit/entity/Arrow
9: invokevirtual #1429               // Method spawnArrow:(Lorg/bukkit/Location;Lorg/bukkit/util/Vector;FFLjava/lang/Class;)Lorg/bukkit/entity/AbstractArrow;
12: checkcast     #1426               // class org/bukkit/entity/Arrow
15: areturn
```

## spawnArrow(Lorg/bukkit/Location;Lorg/bukkit/util/Vector;FFLjava/lang/Class;)Lorg/bukkit/entity/AbstractArrow;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/EntityType.create(Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/entity/Entity;` — 구현
  - `net/minecraft/world/entity/projectile/AbstractArrow.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 없음
  - `net/minecraft/world/entity/projectile/AbstractArrow.moveTo(DDDFF)V` — 없음
  - `net/minecraft/world/entity/projectile/AbstractArrow.shoot(DDDFF)V` — 없음
  - `net/minecraft/server/level/ServerLevel.addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z` — 구현

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1352               // String Location cannot be null
12: invokestatic  #606                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_2
16: ifnull        23
19: iconst_1
20: goto          24
23: iconst_0
24: ldc_w         #1436               // String Vector cannot be null
27: invokestatic  #606                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
30: aload         5
32: ifnull        39
35: iconst_1
36: goto          40
39: iconst_0
40: ldc_w         #1438               // String clazz Entity for the arrow cannot be null
43: invokestatic  #606                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
46: ldc_w         #1440               // class org/bukkit/entity/TippedArrow
49: aload         5
51: invokevirtual #1446               // Method java/lang/Class.isAssignableFrom:(Ljava/lang/Class;)Z
54: ifeq          91
57: getstatic     #1452               // Field net/minecraft/world/entity/EntityType.ARROW:Lnet/minecraft/world/entity/EntityType;
60: aload_0
61: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
64: invokevirtual #1456               // Method net/minecraft/world/entity/EntityType.create:(Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/entity/Entity;
67: checkcast     #1458               // class net/minecraft/world/entity/projectile/AbstractArrow
70: astore        6
72: aload         6
74: invokevirtual #1459               // Method net/minecraft/world/entity/projectile/AbstractArrow.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
77: checkcast     #1426               // class org/bukkit/entity/Arrow
80: getstatic     #1465               // Field org/bukkit/potion/PotionType.WATER:Lorg/bukkit/potion/PotionType;
83: invokeinterface #1469,  2         // InterfaceMethod org/bukkit/entity/Arrow.setBasePotionType:(Lorg/bukkit/potion/PotionType;)V
88: goto          164
91: ldc_w         #1471               // class org/bukkit/entity/SpectralArrow
94: aload         5
96: invokevirtual #1446               // Method java/lang/Class.isAssignableFrom:(Ljava/lang/Class;)Z
99: ifeq          120
102: getstatic     #1474               // Field net/minecraft/world/entity/EntityType.SPECTRAL_ARROW:Lnet/minecraft/world/entity/EntityType;
105: aload_0
106: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
109: invokevirtual #1456               // Method net/minecraft/world/entity/EntityType.create:(Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/entity/Entity;
112: checkcast     #1458               // class net/minecraft/world/entity/projectile/AbstractArrow
115: astore        6
117: goto          164
120: ldc_w         #1476               // class org/bukkit/entity/Trident
123: aload         5
125: invokevirtual #1446               // Method java/lang/Class.isAssignableFrom:(Ljava/lang/Class;)Z
128: ifeq          149
131: getstatic     #1479               // Field net/minecraft/world/entity/EntityType.TRIDENT:Lnet/minecraft/world/entity/EntityType;
134: aload_0
135: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
138: invokevirtual #1456               // Method net/minecraft/world/entity/EntityType.create:(Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/entity/Entity;
141: checkcast     #1458               // class net/minecraft/world/entity/projectile/AbstractArrow
144: astore        6
146: goto          164
149: getstatic     #1452               // Field net/minecraft/world/entity/EntityType.ARROW:Lnet/minecraft/world/entity/EntityType;
152: aload_0
153: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
156: invokevirtual #1456               // Method net/minecraft/world/entity/EntityType.create:(Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/entity/Entity;
159: checkcast     #1458               // class net/minecraft/world/entity/projectile/AbstractArrow
162: astore        6
164: aload         6
166: aload_1
167: invokevirtual #1358               // Method org/bukkit/Location.getX:()D
170: aload_1
171: invokevirtual #1361               // Method org/bukkit/Location.getY:()D
174: aload_1
175: invokevirtual #1363               // Method org/bukkit/Location.getZ:()D
178: aload_1
179: invokevirtual #628                // Method org/bukkit/Location.getYaw:()F
182: aload_1
183: invokevirtual #1482               // Method org/bukkit/Location.getPitch:()F
186: invokevirtual #1486               // Method net/minecraft/world/entity/projectile/AbstractArrow.moveTo:(DDDFF)V
189: aload         6
191: aload_2
192: invokevirtual #1489               // Method org/bukkit/util/Vector.getX:()D
... (생략)
```

## spigot()Lorg/bukkit/World$Spigot;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #492                // Field spigot:Lorg/bukkit/World$Spigot;
4: areturn
```

## strikeLightning(Lorg/bukkit/Location;)Lorg/bukkit/entity/LightningStrike;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: iconst_0
3: invokevirtual #1510               // Method strikeLightning0:(Lorg/bukkit/Location;Z)Lorg/bukkit/entity/LightningStrike;
6: areturn
```

## strikeLightningEffect(Lorg/bukkit/Location;)Lorg/bukkit/entity/LightningStrike;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: iconst_1
3: invokevirtual #1510               // Method strikeLightning0:(Lorg/bukkit/Location;Z)Lorg/bukkit/entity/LightningStrike;
6: areturn
```

## unloadChunk(II)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iload_1
2: iload_2
3: iconst_1
4: invokevirtual #932                // Method unloadChunk:(IIZ)Z
7: ireturn
```

## unloadChunk(IIZ)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iload_1
2: iload_2
3: iload_3
4: invokevirtual #935                // Method unloadChunk0:(IIZ)Z
7: ireturn
```

## unloadChunk(Lorg/bukkit/Chunk;)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: invokeinterface #926,  1          // InterfaceMethod org/bukkit/Chunk.getX:()I
7: aload_1
8: invokeinterface #927,  1          // InterfaceMethod org/bukkit/Chunk.getZ:()I
13: invokevirtual #929                // Method unloadChunk:(II)Z
16: ireturn
```

## unloadChunkRequest(II)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftWorld`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftWorld.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getChunkSource()Lnet/minecraft/server/level/ServerChunkCache;` — 구현
  - `net/minecraft/world/level/ChunkPos.<init>(II)V` — 구현
  - `net/minecraft/server/level/ServerChunkCache.removeRegionTicket(Lnet/minecraft/server/level/TicketType;Lnet/minecraft/world/level/ChunkPos;ILjava/lang/Object;)V` — 구현

```
0: ldc_w         #939                // String chunk unload
3: invokestatic  #944                // Method org/spigotmc/AsyncCatcher.catchOp:(Ljava/lang/String;)V
6: aload_0
7: iload_1
8: iload_2
9: invokevirtual #945                // Method isChunkLoaded:(II)Z
12: ifeq          41
15: aload_0
16: getfield      #241                // Field world:Lnet/minecraft/server/level/ServerLevel;
19: invokevirtual #709                // Method net/minecraft/server/level/ServerLevel.getChunkSource:()Lnet/minecraft/server/level/ServerChunkCache;
22: getstatic     #951                // Field net/minecraft/server/level/TicketType.PLUGIN:Lnet/minecraft/server/level/TicketType;
25: new           #953                // class net/minecraft/world/level/ChunkPos
28: dup
29: iload_1
30: iload_2
31: invokespecial #955                // Method net/minecraft/world/level/ChunkPos."<init>":(II)V
34: iconst_0
35: getstatic     #961                // Field net/minecraft/util/Unit.INSTANCE:Lnet/minecraft/util/Unit;
38: invokevirtual #965                // Method net/minecraft/server/level/ServerChunkCache.removeRegionTicket:(Lnet/minecraft/server/level/TicketType;Lnet/minecraft/world/level/ChunkPos;ILjava/lang/Object;)V
41: iconst_1
42: ireturn
```

