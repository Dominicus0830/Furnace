# org.bukkit.entity.Entity

빠진 추상 멤버 28개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## broadcastHurtAnimation(Ljava/util/Collection;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: aload_0
2: invokeinterface #1658,  2         // InterfaceMethod java/util/Collection.contains:(Ljava/lang/Object;)Z
7: ifne          14
10: iconst_1
11: goto          15
14: iconst_0
15: ldc_w         #1660               // String Cannot broadcast hurt animation to self without a yaw
18: invokestatic  #156                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
21: aload_1
22: invokeinterface #1661,  1         // InterfaceMethod java/util/Collection.iterator:()Ljava/util/Iterator;
27: astore_2
28: aload_2
29: invokeinterface #639,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
34: ifeq          59
37: aload_2
38: invokeinterface #643,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
43: checkcast     #1058               // class org/bukkit/entity/Player
46: astore_3
47: aload_3
48: checkcast     #1060               // class org/bukkit/craftbukkit/entity/CraftPlayer
51: fconst_0
52: aload_0
53: invokevirtual #1665               // Method org/bukkit/craftbukkit/entity/CraftPlayer.sendHurtAnimation:(FLorg/bukkit/entity/Entity;)V
56: goto          28
59: return
```

## collidesAt(Lorg/bukkit/Location;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Entity.getBoundingBoxAt(DDD)Lnet/minecraft/world/phys/AABB;` — 없음
  - `net/minecraft/world/entity/Entity.level()Lnet/minecraft/world/level/Level;` — 구현
  - `net/minecraft/world/level/Level.noCollision(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Z` — 없음

```
0: aload_0
1: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
4: aload_1
5: invokevirtual #573                // Method org/bukkit/Location.getX:()D
8: aload_1
9: invokevirtual #574                // Method org/bukkit/Location.getY:()D
12: aload_1
13: invokevirtual #575                // Method org/bukkit/Location.getZ:()D
16: invokevirtual #1481               // Method net/minecraft/world/entity/Entity.getBoundingBoxAt:(DDD)Lnet/minecraft/world/phys/AABB;
19: astore_2
20: aload_0
21: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
24: invokevirtual #426                // Method net/minecraft/world/entity/Entity.level:()Lnet/minecraft/world/level/Level;
27: aload_0
28: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
31: aload_2
32: invokevirtual #1627               // Method net/minecraft/world/level/Level.noCollision:(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Z
35: ifne          42
38: iconst_1
39: goto          43
42: iconst_0
43: ireturn
```

## copy()Lorg/bukkit/entity/Entity;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Entity.level()Lnet/minecraft/world/level/Level;` — 구현
  - `net/minecraft/world/entity/Entity.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 구현

```
0: aload_0
1: aload_0
2: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
5: invokevirtual #426                // Method net/minecraft/world/entity/Entity.level:()Lnet/minecraft/world/level/Level;
8: invokevirtual #1374               // Method copy:(Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/entity/Entity;
11: astore_1
12: aload_1
13: ifnull        20
16: iconst_1
17: goto          21
20: iconst_0
21: ldc_w         #1376               // String Error creating new entity.
24: invokestatic  #156                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
27: aload_1
28: invokevirtual #647                // Method net/minecraft/world/entity/Entity.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
31: areturn
```

## copy(Lorg/bukkit/Location;)Lorg/bukkit/entity/Entity;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Entity.setPos(DDD)V` — 구현
  - `net/minecraft/world/entity/Entity.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 구현

```
0: aload_1
1: invokevirtual #505                // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
4: ifnull        11
7: iconst_1
8: goto          12
11: iconst_0
12: ldc_w         #1379               // String Location has no world
15: invokestatic  #156                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
18: aload_0
19: aload_1
20: invokevirtual #505                // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
23: checkcast     #542                // class org/bukkit/craftbukkit/CraftWorld
26: invokevirtual #545                // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
29: invokevirtual #1374               // Method copy:(Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/entity/Entity;
32: astore_2
33: aload_2
34: ifnull        41
37: iconst_1
38: goto          42
41: iconst_0
42: ldc_w         #1376               // String Error creating new entity.
45: invokestatic  #156                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
48: aload_2
49: aload_1
50: invokevirtual #573                // Method org/bukkit/Location.getX:()D
53: aload_1
54: invokevirtual #574                // Method org/bukkit/Location.getY:()D
57: aload_1
58: invokevirtual #575                // Method org/bukkit/Location.getZ:()D
61: invokevirtual #1383               // Method net/minecraft/world/entity/Entity.setPos:(DDD)V
64: aload_1
65: invokevirtual #505                // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
68: aload_2
69: invokevirtual #647                // Method net/minecraft/world/entity/Entity.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
72: invokeinterface #1387,  2         // InterfaceMethod org/bukkit/World.addEntity:(Lorg/bukkit/entity/Entity;)Lorg/bukkit/entity/Entity;
77: areturn
```

## createSnapshot()Lorg/bukkit/entity/EntitySnapshot;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokestatic  #1370               // Method org/bukkit/craftbukkit/entity/CraftEntitySnapshot.create:(Lorg/bukkit/craftbukkit/entity/CraftEntity;)Lorg/bukkit/craftbukkit/entity/CraftEntitySnapshot;
4: areturn
```

## fromMobSpawner()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
4: getfield      #1533               // Field net/minecraft/world/entity/Entity.spawnedViaMobSpawner:Z
7: ireturn
```

## getAsString()Ljava/lang/String;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/nbt/CompoundTag.<init>()V` — 구현
  - `net/minecraft/world/entity/Entity.saveAsPassenger(Lnet/minecraft/nbt/CompoundTag;Z)Z` — 구현
  - `net/minecraft/nbt/CompoundTag.getAsString()Ljava/lang/String;` — 없음

```
0: new           #1354               // class net/minecraft/nbt/CompoundTag
3: dup
4: invokespecial #1355               // Method net/minecraft/nbt/CompoundTag."<init>":()V
7: astore_1
8: aload_0
9: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
12: aload_1
13: iconst_0
14: invokevirtual #1359               // Method net/minecraft/world/entity/Entity.saveAsPassenger:(Lnet/minecraft/nbt/CompoundTag;Z)Z
17: ifne          22
20: aconst_null
21: areturn
22: aload_1
23: invokevirtual #1361               // Method net/minecraft/nbt/CompoundTag.getAsString:()Ljava/lang/String;
26: areturn
```

## getEntitySpawnReason()Lorg/bukkit/event/entity/CreatureSpawnEvent$SpawnReason;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
4: getfield      #1539               // Field net/minecraft/world/entity/Entity.spawnReason:Lorg/bukkit/event/entity/CreatureSpawnEvent$SpawnReason;
7: areturn
```

## getLastDamageCause()Lorg/bukkit/event/entity/EntityDamageEvent;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftComplexPart`
- 고칠 파일: `(compat 에 같은 이름 파일 없음: 새로 만들 것)`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #42                 // Method getParent:()Lorg/bukkit/entity/ComplexLivingEntity;
4: invokeinterface #50,  1           // InterfaceMethod org/bukkit/entity/ComplexLivingEntity.getLastDamageCause:()Lorg/bukkit/event/entity/EntityDamageEvent;
9: areturn
```

## getOrigin()Lorg/bukkit/Location;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Entity.getOriginVector()Lorg/bukkit/util/Vector;` — 없음
  - `net/minecraft/world/entity/Entity.getOriginWorld()Ljava/util/UUID;` — 없음

```
0: aload_0
1: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
4: invokevirtual #1515               // Method net/minecraft/world/entity/Entity.getOriginVector:()Lorg/bukkit/util/Vector;
7: astore_1
8: aload_1
9: ifnonnull     14
12: aconst_null
13: areturn
14: aload_0
15: invokevirtual #242                // Method getWorld:()Lorg/bukkit/World;
18: astore_2
19: aload_0
20: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
23: invokevirtual #1518               // Method net/minecraft/world/entity/Entity.getOriginWorld:()Ljava/util/UUID;
26: ifnull        40
29: aload_0
30: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
33: invokevirtual #1518               // Method net/minecraft/world/entity/Entity.getOriginWorld:()Ljava/util/UUID;
36: invokestatic  #1523               // Method org/bukkit/Bukkit.getWorld:(Ljava/util/UUID;)Lorg/bukkit/World;
39: astore_2
40: aload_1
41: aload_2
42: invokevirtual #1527               // Method org/bukkit/util/Vector.toLocation:(Lorg/bukkit/World;)Lorg/bukkit/Location;
45: areturn
```

## getScoreboardEntryName()Ljava/lang/String;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Entity.getScoreboardName()Ljava/lang/String;` — 없음

```
0: aload_0
1: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
4: invokevirtual #324                // Method net/minecraft/world/entity/Entity.getScoreboardName:()Ljava/lang/String;
7: areturn
```

## getSpawnCategory()Lorg/bukkit/entity/SpawnCategory;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Entity.getType()Lnet/minecraft/world/entity/EntityType;` — 구현
  - `net/minecraft/world/entity/EntityType.getCategory()Lnet/minecraft/world/entity/MobCategory;` — 구현

```
0: aload_0
1: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
4: invokevirtual #137                // Method net/minecraft/world/entity/Entity.getType:()Lnet/minecraft/world/entity/EntityType;
7: invokevirtual #1343               // Method net/minecraft/world/entity/EntityType.getCategory:()Lnet/minecraft/world/entity/MobCategory;
10: invokestatic  #1348               // Method org/bukkit/craftbukkit/util/CraftSpawnCategory.toBukkit:(Lnet/minecraft/world/entity/MobCategory;)Lorg/bukkit/entity/SpawnCategory;
13: areturn
```

## getSwimHighSpeedSplashSound()Lorg/bukkit/Sound;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Entity.getSwimHighSpeedSplashSound0()Lnet/minecraft/sounds/SoundEvent;` — 없음

```
0: aload_0
1: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
4: invokevirtual #884                // Method net/minecraft/world/entity/Entity.getSwimHighSpeedSplashSound0:()Lnet/minecraft/sounds/SoundEvent;
7: invokestatic  #876                // Method org/bukkit/craftbukkit/CraftSound.minecraftToBukkit:(Lnet/minecraft/sounds/SoundEvent;)Lorg/bukkit/Sound;
10: areturn
```

## getSwimSound()Lorg/bukkit/Sound;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Entity.getSwimSound0()Lnet/minecraft/sounds/SoundEvent;` — 없음

```
0: aload_0
1: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
4: invokevirtual #871                // Method net/minecraft/world/entity/Entity.getSwimSound0:()Lnet/minecraft/sounds/SoundEvent;
7: invokestatic  #876                // Method org/bukkit/craftbukkit/CraftSound.minecraftToBukkit:(Lnet/minecraft/sounds/SoundEvent;)Lorg/bukkit/Sound;
10: areturn
```

## getSwimSplashSound()Lorg/bukkit/Sound;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Entity.getSwimSplashSound0()Lnet/minecraft/sounds/SoundEvent;` — 없음

```
0: aload_0
1: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
4: invokevirtual #880                // Method net/minecraft/world/entity/Entity.getSwimSplashSound0:()Lnet/minecraft/sounds/SoundEvent;
7: invokestatic  #876                // Method org/bukkit/craftbukkit/CraftSound.minecraftToBukkit:(Lnet/minecraft/sounds/SoundEvent;)Lorg/bukkit/Sound;
10: areturn
```

## getTrackedBy()Ljava/util/Set;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getChunkSource()Lnet/minecraft/server/level/ServerChunkCache;` — 구현
  - `net/minecraft/server/network/ServerPlayerConnection.getPlayer()Lnet/minecraft/server/level/ServerPlayer;` — 없음
  - `net/minecraft/server/level/ServerPlayer.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftPlayer;` — 구현

```
0: aload_0
1: getfield      #131                // Field entity:Lnet/minecraft/world/entity/Entity;
4: getfield      #535                // Field net/minecraft/world/entity/Entity.generation:Z
7: ifne          14
10: iconst_1
11: goto          15
14: iconst_0
15: ldc_w         #1076               // String Cannot get tracking players during world generation
18: invokestatic  #540                // Method com/google/common/base/Preconditions.checkState:(ZLjava/lang/Object;)V
21: invokestatic  #1079               // Method com/google/common/collect/ImmutableSet.builder:()Lcom/google/common/collect/ImmutableSet$Builder;
24: astore_1
25: aload_0
26: invokevirtual #242                // Method getWorld:()Lorg/bukkit/World;
29: checkcast     #542                // class org/bukkit/craftbukkit/CraftWorld
32: invokevirtual #545                // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
35: astore_2
36: aload_2
37: invokevirtual #1085               // Method net/minecraft/server/level/ServerLevel.getChunkSource:()Lnet/minecraft/server/level/ServerChunkCache;
40: getfield      #1091               // Field net/minecraft/server/level/ServerChunkCache.chunkMap:Lnet/minecraft/server/level/ChunkMap;
43: getfield      #1095               // Field net/minecraft/server/level/ChunkMap.entityMap:Lit/unimi/dsi/fastutil/ints/Int2ObjectMap;
46: aload_0
47: invokevirtual #328                // Method getEntityId:()I
50: invokeinterface #1098,  2         // InterfaceMethod it/unimi/dsi/fastutil/ints/Int2ObjectMap.get:(I)Ljava/lang/Object;
55: checkcast     #50                 // class net/minecraft/server/level/ChunkMap$TrackedEntity
58: astore_3
59: aload_3
60: ifnull        114
63: aload_3
64: getfield      #1101               // Field net/minecraft/server/level/ChunkMap$TrackedEntity.seenBy:Ljava/util/Set;
67: invokeinterface #1102,  1         // InterfaceMethod java/util/Set.iterator:()Ljava/util/Iterator;
72: astore        4
74: aload         4
76: invokeinterface #639,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
81: ifeq          114
84: aload         4
86: invokeinterface #643,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
91: checkcast     #1104               // class net/minecraft/server/network/ServerPlayerConnection
94: astore        5
96: aload_1
97: aload         5
99: invokeinterface #1108,  1         // InterfaceMethod net/minecraft/server/network/ServerPlayerConnection.getPlayer:()Lnet/minecraft/server/level/ServerPlayer;
104: invokevirtual #1111               // Method net/minecraft/server/level/ServerPlayer.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftPlayer;
107: invokevirtual #1114               // Method com/google/common/collect/ImmutableSet$Builder.add:(Ljava/lang/Object;)Lcom/google/common/collect/ImmutableSet$Builder;
110: pop
111: goto          74
114: aload_1
115: invokevirtual #1117               // Method com/google/common/collect/ImmutableSet$Builder.build:()Lcom/google/common/collect/ImmutableSet;
118: areturn
```

## getTrackedPlayers()Ljava/util/Set;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Entity.level()Lnet/minecraft/world/level/Level;` — 구현
  - `net/minecraft/server/level/ServerLevel.getChunkSource()Lnet/minecraft/server/level/ServerChunkCache;` — 구현
  - `net/minecraft/world/entity/Entity.getId()I` — 구현
  - `net/minecraft/server/network/ServerPlayerConnection.getPlayer()Lnet/minecraft/server/level/ServerPlayer;` — 없음
  - `net/minecraft/server/level/ServerPlayer.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftPlayer;` — 구현

```
0: aload_0
1: getfield      #131                // Field entity:Lnet/minecraft/world/entity/Entity;
4: invokevirtual #426                // Method net/minecraft/world/entity/Entity.level:()Lnet/minecraft/world/level/Level;
7: checkcast     #1081               // class net/minecraft/server/level/ServerLevel
10: astore_1
11: aload_1
12: ifnonnull     19
15: aconst_null
16: goto          44
19: aload_1
20: invokevirtual #1085               // Method net/minecraft/server/level/ServerLevel.getChunkSource:()Lnet/minecraft/server/level/ServerChunkCache;
23: getfield      #1091               // Field net/minecraft/server/level/ServerChunkCache.chunkMap:Lnet/minecraft/server/level/ChunkMap;
26: getfield      #1095               // Field net/minecraft/server/level/ChunkMap.entityMap:Lit/unimi/dsi/fastutil/ints/Int2ObjectMap;
29: aload_0
30: getfield      #131                // Field entity:Lnet/minecraft/world/entity/Entity;
33: invokevirtual #659                // Method net/minecraft/world/entity/Entity.getId:()I
36: invokeinterface #1098,  2         // InterfaceMethod it/unimi/dsi/fastutil/ints/Int2ObjectMap.get:(I)Ljava/lang/Object;
41: checkcast     #50                 // class net/minecraft/server/level/ChunkMap$TrackedEntity
44: astore_2
45: aload_2
46: ifnonnull     53
49: invokestatic  #1571               // Method java/util/Collections.emptySet:()Ljava/util/Set;
52: areturn
53: new           #1573               // class java/util/HashSet
56: dup
57: aload_2
58: getfield      #1101               // Field net/minecraft/server/level/ChunkMap$TrackedEntity.seenBy:Ljava/util/Set;
61: invokeinterface #1574,  1         // InterfaceMethod java/util/Set.size:()I
66: invokespecial #1575               // Method java/util/HashSet."<init>":(I)V
69: astore_3
70: aload_2
71: getfield      #1101               // Field net/minecraft/server/level/ChunkMap$TrackedEntity.seenBy:Ljava/util/Set;
74: invokeinterface #1102,  1         // InterfaceMethod java/util/Set.iterator:()Ljava/util/Iterator;
79: astore        4
81: aload         4
83: invokeinterface #639,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
88: ifeq          126
91: aload         4
93: invokeinterface #643,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
98: checkcast     #1104               // class net/minecraft/server/network/ServerPlayerConnection
101: astore        5
103: aload_3
104: aload         5
106: invokeinterface #1108,  1         // InterfaceMethod net/minecraft/server/network/ServerPlayerConnection.getPlayer:()Lnet/minecraft/server/level/ServerPlayer;
111: invokevirtual #1111               // Method net/minecraft/server/level/ServerPlayer.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftPlayer;
114: invokevirtual #1578               // Method org/bukkit/craftbukkit/entity/CraftPlayer.getPlayer:()Lorg/bukkit/entity/Player;
117: invokeinterface #1579,  2         // InterfaceMethod java/util/Set.add:(Ljava/lang/Object;)Z
122: pop
123: goto          81
126: aload_3
127: areturn
```

## isInWorld()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
4: getfield      #1351               // Field net/minecraft/world/entity/Entity.inWorld:Z
7: ireturn
```

## isTicking()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Entity.isTicking()Z` — 없음

```
0: aload_0
1: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
4: invokevirtual #1565               // Method net/minecraft/world/entity/Entity.isTicking:()Z
7: ireturn
```

## isVisibleByDefault()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
4: getfield      #1053               // Field net/minecraft/world/entity/Entity.visibleByDefault:Z
7: ireturn
```

## playEffect(Lorg/bukkit/EntityEffect;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Entity.level()Lnet/minecraft/world/level/Level;` — 구현
  - `net/minecraft/world/level/Level.broadcastEntityEvent(Lnet/minecraft/world/entity/Entity;B)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #845                // String Type cannot be null
12: invokestatic  #156                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: getfield      #131                // Field entity:Lnet/minecraft/world/entity/Entity;
19: getfield      #535                // Field net/minecraft/world/entity/Entity.generation:Z
22: ifne          29
25: iconst_1
26: goto          30
29: iconst_0
30: ldc_w         #847                // String Cannot play effect during world generation
33: invokestatic  #540                // Method com/google/common/base/Preconditions.checkState:(ZLjava/lang/Object;)V
36: aload_1
37: invokevirtual #852                // Method org/bukkit/EntityEffect.getApplicable:()Ljava/lang/Class;
40: aload_0
41: invokevirtual #855                // Method java/lang/Class.isInstance:(Ljava/lang/Object;)Z
44: ifeq          65
47: aload_0
48: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
51: invokevirtual #426                // Method net/minecraft/world/entity/Entity.level:()Lnet/minecraft/world/level/Level;
54: aload_0
55: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
58: aload_1
59: invokevirtual #859                // Method org/bukkit/EntityEffect.getData:()B
62: invokevirtual #863                // Method net/minecraft/world/level/Level.broadcastEntityEvent:(Lnet/minecraft/world/entity/Entity;B)V
65: return
```

## setLastDamageCause(Lorg/bukkit/event/entity/EntityDamageEvent;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftComplexPart`
- 고칠 파일: `(compat 에 같은 이름 파일 없음: 새로 만들 것)`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #42                 // Method getParent:()Lorg/bukkit/entity/ComplexLivingEntity;
4: aload_1
5: invokeinterface #44,  2           // InterfaceMethod org/bukkit/entity/ComplexLivingEntity.setLastDamageCause:(Lorg/bukkit/event/entity/EntityDamageEvent;)V
10: return
```

## setVisibleByDefault(Z)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
4: getfield      #1053               // Field net/minecraft/world/entity/Entity.visibleByDefault:Z
7: iload_1
8: if_icmpeq     112
11: iload_1
12: ifeq          61
15: aload_0
16: getfield      #129                // Field server:Lorg/bukkit/craftbukkit/CraftServer;
19: invokevirtual #1056               // Method org/bukkit/craftbukkit/CraftServer.getOnlinePlayers:()Ljava/util/List;
22: invokeinterface #634,  1          // InterfaceMethod java/util/List.iterator:()Ljava/util/Iterator;
27: astore_2
28: aload_2
29: invokeinterface #639,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
34: ifeq          58
37: aload_2
38: invokeinterface #643,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
43: checkcast     #1058               // class org/bukkit/entity/Player
46: astore_3
47: aload_3
48: checkcast     #1060               // class org/bukkit/craftbukkit/entity/CraftPlayer
51: aload_0
52: invokevirtual #1064               // Method org/bukkit/craftbukkit/entity/CraftPlayer.resetAndShowEntity:(Lorg/bukkit/entity/Entity;)V
55: goto          28
58: goto          104
61: aload_0
62: getfield      #129                // Field server:Lorg/bukkit/craftbukkit/CraftServer;
65: invokevirtual #1056               // Method org/bukkit/craftbukkit/CraftServer.getOnlinePlayers:()Ljava/util/List;
68: invokeinterface #634,  1          // InterfaceMethod java/util/List.iterator:()Ljava/util/Iterator;
73: astore_2
74: aload_2
75: invokeinterface #639,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
80: ifeq          104
83: aload_2
84: invokeinterface #643,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
89: checkcast     #1058               // class org/bukkit/entity/Player
92: astore_3
93: aload_3
94: checkcast     #1060               // class org/bukkit/craftbukkit/entity/CraftPlayer
97: aload_0
98: invokevirtual #1067               // Method org/bukkit/craftbukkit/entity/CraftPlayer.resetAndHideEntity:(Lorg/bukkit/entity/Entity;)V
101: goto          74
104: aload_0
105: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
108: iload_1
109: putfield      #1053               // Field net/minecraft/world/entity/Entity.visibleByDefault:Z
112: return
```

## spawnAt(Lorg/bukkit/Location;Lorg/bukkit/event/entity/CreatureSpawnEvent$SpawnReason;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Entity.setLevel(Lnet/minecraft/world/level/Level;)V` — 없음
  - `net/minecraft/world/entity/Entity.setPos(DDD)V` — 구현
  - `net/minecraft/world/entity/Entity.setRot(FF)V` — 구현
  - `net/minecraft/world/entity/Entity.level()Lnet/minecraft/world/level/Level;` — 구현
  - `net/minecraft/world/level/Level.addFreshEntity(Lnet/minecraft/world/entity/Entity;Lorg/bukkit/event/entity/CreatureSpawnEvent$SpawnReason;)Z` — 없음

```
0: aload_1
1: ldc_w         #483                // String location cannot be null
4: invokestatic  #1320               // Method com/google/common/base/Preconditions.checkNotNull:(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
7: pop
8: aload_2
9: ldc_w         #1586               // String reason cannot be null
12: invokestatic  #1320               // Method com/google/common/base/Preconditions.checkNotNull:(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
15: pop
16: aload_0
17: getfield      #131                // Field entity:Lnet/minecraft/world/entity/Entity;
20: aload_1
21: invokevirtual #505                // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
24: checkcast     #542                // class org/bukkit/craftbukkit/CraftWorld
27: invokevirtual #545                // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
30: invokevirtual #1590               // Method net/minecraft/world/entity/Entity.setLevel:(Lnet/minecraft/world/level/Level;)V
33: aload_0
34: getfield      #131                // Field entity:Lnet/minecraft/world/entity/Entity;
37: aload_1
38: invokevirtual #573                // Method org/bukkit/Location.getX:()D
41: aload_1
42: invokevirtual #574                // Method org/bukkit/Location.getY:()D
45: aload_1
46: invokevirtual #575                // Method org/bukkit/Location.getZ:()D
49: invokevirtual #1383               // Method net/minecraft/world/entity/Entity.setPos:(DDD)V
52: aload_0
53: getfield      #131                // Field entity:Lnet/minecraft/world/entity/Entity;
56: aload_1
57: invokevirtual #561                // Method org/bukkit/Location.getYaw:()F
60: aload_1
61: invokevirtual #558                // Method org/bukkit/Location.getPitch:()F
64: invokevirtual #1593               // Method net/minecraft/world/entity/Entity.setRot:(FF)V
67: aload_0
68: getfield      #131                // Field entity:Lnet/minecraft/world/entity/Entity;
71: getfield      #726                // Field net/minecraft/world/entity/Entity.valid:Z
74: ifne          99
77: aload_0
78: getfield      #131                // Field entity:Lnet/minecraft/world/entity/Entity;
81: invokevirtual #426                // Method net/minecraft/world/entity/Entity.level:()Lnet/minecraft/world/level/Level;
84: aload_0
85: getfield      #131                // Field entity:Lnet/minecraft/world/entity/Entity;
88: aload_2
89: invokevirtual #1597               // Method net/minecraft/world/level/Level.addFreshEntity:(Lnet/minecraft/world/entity/Entity;Lorg/bukkit/event/entity/CreatureSpawnEvent$SpawnReason;)Z
92: ifeq          99
95: iconst_1
96: goto          100
99: iconst_0
100: ireturn
```

## teamDisplayName()Lnet/kyori/adventure/text/Component;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Entity.getDisplayName()Lnet/minecraft/network/chat/Component;` — 없음

```
0: aload_0
1: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
4: invokevirtual #1147               // Method net/minecraft/world/entity/Entity.getDisplayName:()Lnet/minecraft/network/chat/Component;
7: invokestatic  #954                // Method io/papermc/paper/adventure/PaperAdventure.asAdventure:(Lnet/minecraft/network/chat/Component;)Lnet/kyori/adventure/text/Component;
10: areturn
```

## teleport(Lorg/bukkit/Location;Lorg/bukkit/event/player/PlayerTeleportEvent$TeleportCause;[Lio/papermc/paper/entity/TeleportFlag;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Entity.isVehicle()Z` — 없음
  - `net/minecraft/world/entity/Entity.isPassenger()Z` — 구현
  - `net/minecraft/world/entity/Entity.isRemoved()Z` — 구현
  - `net/minecraft/world/entity/Entity.stopRiding()V` — 구현
  - `net/minecraft/world/level/portal/DimensionTransition.<init>(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;FFLnet/minecraft/world/level/portal/DimensionTransition$PostDimensionTransition;Lorg/bukkit/event/player/PlayerTeleportEvent$TeleportCause;)V` — 클래스 없음
  - `net/minecraft/world/entity/Entity.changeDimension(Lnet/minecraft/world/level/portal/DimensionTransition;)Lnet/minecraft/world/entity/Entity;` — 없음
  - `net/minecraft/world/entity/Entity.moveTo(DDDFF)V` — 구현
  - `net/minecraft/world/entity/Entity.setYHeadRot(F)V` — 구현

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #483                // String location cannot be null
12: invokestatic  #156                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: invokevirtual #484                // Method org/bukkit/Location.checkFinite:()V
19: aload_3
20: invokestatic  #490                // InterfaceMethod java/util/Set.of:([Ljava/lang/Object;)Ljava/util/Set;
23: astore        4
25: aload         4
27: getstatic     #494                // Field io/papermc/paper/entity/TeleportFlag$EntityState.RETAIN_VEHICLE:Lio/papermc/paper/entity/TeleportFlag$EntityState;
30: invokeinterface #498,  2          // InterfaceMethod java/util/Set.contains:(Ljava/lang/Object;)Z
35: ifne          42
38: iconst_1
39: goto          43
42: iconst_0
43: istore        5
45: aload         4
47: getstatic     #501                // Field io/papermc/paper/entity/TeleportFlag$EntityState.RETAIN_PASSENGERS:Lio/papermc/paper/entity/TeleportFlag$EntityState;
50: invokeinterface #498,  2          // InterfaceMethod java/util/Set.contains:(Ljava/lang/Object;)Z
55: istore        6
57: aload         4
59: getstatic     #501                // Field io/papermc/paper/entity/TeleportFlag$EntityState.RETAIN_PASSENGERS:Lio/papermc/paper/entity/TeleportFlag$EntityState;
62: invokeinterface #498,  2          // InterfaceMethod java/util/Set.contains:(Ljava/lang/Object;)Z
67: ifeq          93
70: aload_0
71: getfield      #131                // Field entity:Lnet/minecraft/world/entity/Entity;
74: invokevirtual #504                // Method net/minecraft/world/entity/Entity.isVehicle:()Z
77: ifeq          93
80: aload_1
81: invokevirtual #505                // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
84: aload_0
85: invokevirtual #242                // Method getWorld:()Lorg/bukkit/World;
88: if_acmpeq     93
91: iconst_0
92: ireturn
93: iload         5
95: ifne          121
98: aload_0
99: getfield      #131                // Field entity:Lnet/minecraft/world/entity/Entity;
102: invokevirtual #508                // Method net/minecraft/world/entity/Entity.isPassenger:()Z
105: ifeq          121
108: aload_1
109: invokevirtual #505                // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
112: aload_0
113: invokevirtual #242                // Method getWorld:()Lorg/bukkit/World;
116: if_acmpeq     121
119: iconst_0
120: ireturn
121: iload         6
123: ifne          136
126: aload_0
127: getfield      #131                // Field entity:Lnet/minecraft/world/entity/Entity;
130: invokevirtual #504                // Method net/minecraft/world/entity/Entity.isVehicle:()Z
133: ifne          146
136: aload_0
137: getfield      #131                // Field entity:Lnet/minecraft/world/entity/Entity;
140: invokevirtual #511                // Method net/minecraft/world/entity/Entity.isRemoved:()Z
143: ifeq          148
146: iconst_0
147: ireturn
148: new           #513                // class org/bukkit/event/entity/EntityTeleportEvent
151: dup
152: aload_0
153: aload_0
154: invokevirtual #515                // Method getLocation:()Lorg/bukkit/Location;
157: aload_1
158: invokespecial #518                // Method org/bukkit/event/entity/EntityTeleportEvent."<init>":(Lorg/bukkit/entity/Entity;Lorg/bukkit/Location;Lorg/bukkit/Location;)V
161: astore        7
163: aload         7
165: invokevirtual #521                // Method org/bukkit/event/entity/EntityTeleportEvent.callEvent:()Z
168: ifeq          179
171: aload         7
173: invokevirtual #524                // Method org/bukkit/event/entity/EntityTeleportEvent.getTo:()Lorg/bukkit/Location;
176: ifnonnull     181
179: iconst_0
180: ireturn
... (생략)
```

## teleportAsync(Lorg/bukkit/Location;Lorg/bukkit/event/player/PlayerTeleportEvent$TeleportCause;[Lio/papermc/paper/entity/TeleportFlag;)Ljava/util/concurrent/CompletableFuture;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Entity.getBoundingBoxAt(DDD)Lnet/minecraft/world/phys/AABB;` — 없음
  - `net/minecraft/server/level/ServerLevel.loadChunksForMoveAsync(Lnet/minecraft/world/phys/AABB;Lca/spottedleaf/concurrentutil/executor/standard/PrioritisedExecutor$Priority;Ljava/util/function/Consumer;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1472               // String location
12: invokestatic  #156                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: invokevirtual #484                // Method org/bukkit/Location.checkFinite:()V
19: aload_1
20: invokevirtual #1475               // Method org/bukkit/Location.clone:()Lorg/bukkit/Location;
23: astore        4
25: aload         4
27: invokevirtual #505                // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
30: checkcast     #542                // class org/bukkit/craftbukkit/CraftWorld
33: invokevirtual #545                // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
36: astore        5
38: new           #1477               // class java/util/concurrent/CompletableFuture
41: dup
42: invokespecial #1478               // Method java/util/concurrent/CompletableFuture."<init>":()V
45: astore        6
47: aload         5
49: aload_0
50: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
53: aload         4
55: invokevirtual #573                // Method org/bukkit/Location.getX:()D
58: aload         4
60: invokevirtual #574                // Method org/bukkit/Location.getY:()D
63: aload         4
65: invokevirtual #575                // Method org/bukkit/Location.getZ:()D
68: invokevirtual #1481               // Method net/minecraft/world/entity/Entity.getBoundingBoxAt:(DDD)Lnet/minecraft/world/phys/AABB;
71: aload_0
72: instanceof    #1060               // class org/bukkit/craftbukkit/entity/CraftPlayer
75: ifeq          84
78: getstatic     #1485               // Field ca/spottedleaf/concurrentutil/executor/standard/PrioritisedExecutor$Priority.HIGHER:Lca/spottedleaf/concurrentutil/executor/standard/PrioritisedExecutor$Priority;
81: goto          87
84: getstatic     #1489               // Field ca/spottedleaf/concurrentutil/executor/standard/PrioritisedExecutor$Priority.NORMAL:Lca/spottedleaf/concurrentutil/executor/standard/PrioritisedExecutor$Priority;
87: aload_0
88: aload         5
90: aload         6
92: aload         4
94: aload_2
95: aload_3
96: invokedynamic #1501,  0           // InvokeDynamic #7:accept:(Lorg/bukkit/craftbukkit/entity/CraftEntity;Lnet/minecraft/server/level/ServerLevel;Ljava/util/concurrent/CompletableFuture;Lorg/bukkit/Location;Lorg/bukkit/event/player/PlayerTeleportEvent$TeleportCause;[Lio/papermc/paper/entity/TeleportFlag;)Ljava/util/function/Consumer;
101: invokevirtual #1505               // Method net/minecraft/server/level/ServerLevel.loadChunksForMoveAsync:(Lnet/minecraft/world/phys/AABB;Lca/spottedleaf/concurrentutil/executor/standard/PrioritisedExecutor$Priority;Ljava/util/function/Consumer;)V
104: aload         6
106: areturn
```

## wouldCollideUsing(Lorg/bukkit/util/BoundingBox;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/phys/AABB.<init>(DDDDDD)V` — 구현
  - `net/minecraft/world/entity/Entity.level()Lnet/minecraft/world/level/Level;` — 구현
  - `net/minecraft/world/level/Level.noCollision(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Z` — 없음

```
0: new           #386                // class net/minecraft/world/phys/AABB
3: dup
4: aload_1
5: invokevirtual #1633               // Method org/bukkit/util/BoundingBox.getMinX:()D
8: aload_1
9: invokevirtual #1636               // Method org/bukkit/util/BoundingBox.getMinY:()D
12: aload_1
13: invokevirtual #1639               // Method org/bukkit/util/BoundingBox.getMinZ:()D
16: aload_1
17: invokevirtual #1642               // Method org/bukkit/util/BoundingBox.getMaxX:()D
20: aload_1
21: invokevirtual #1645               // Method org/bukkit/util/BoundingBox.getMaxY:()D
24: aload_1
25: invokevirtual #1648               // Method org/bukkit/util/BoundingBox.getMaxZ:()D
28: invokespecial #1649               // Method net/minecraft/world/phys/AABB."<init>":(DDDDDD)V
31: astore_2
32: aload_0
33: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
36: invokevirtual #426                // Method net/minecraft/world/entity/Entity.level:()Lnet/minecraft/world/level/Level;
39: aload_0
40: invokevirtual #370                // Method getHandle:()Lnet/minecraft/world/entity/Entity;
43: aload_2
44: invokevirtual #1627               // Method net/minecraft/world/level/Level.noCollision:(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Z
47: ifne          54
50: iconst_1
51: goto          55
54: iconst_0
55: ireturn
```

