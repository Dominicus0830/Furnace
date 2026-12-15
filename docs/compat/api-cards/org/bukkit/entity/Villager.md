# org.bukkit.entity.Villager

빠진 추상 멤버 13개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## addTrades(I)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVillager`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVillager.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/npc/Villager.updateTrades(I)Z` — 없음

```
0: iload_1
1: ifle          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #213                // String Number of trades unlocked must be positive
11: invokestatic  #102                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/npc/Villager;
18: iload_1
19: invokevirtual #216                // Method net/minecraft/world/entity/npc/Villager.updateTrades:(I)Z
22: ireturn
```

## clearReputations()V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVillager`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVillager.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/npc/Villager.getGossips()Lnet/minecraft/world/entity/ai/gossip/GossipContainer;` — 없음

```
0: aload_0
1: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/npc/Villager;
4: invokevirtual #343                // Method net/minecraft/world/entity/npc/Villager.getGossips:()Lnet/minecraft/world/entity/ai/gossip/GossipContainer;
7: getfield      #346                // Field net/minecraft/world/entity/ai/gossip/GossipContainer.gossips:Ljava/util/Map;
10: invokeinterface #467,  1          // InterfaceMethod java/util/Map.clear:()V
15: return
```

## getReputation(Ljava/util/UUID;)Lcom/destroystokyo/paper/entity/villager/Reputation;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVillager`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVillager.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/npc/Villager.getGossips()Lnet/minecraft/world/entity/ai/gossip/GossipContainer;` — 없음
  - `net/minecraft/world/entity/ai/gossip/GossipContainer$EntityGossips.getPaperReputation()Lcom/destroystokyo/paper/entity/villager/Reputation;` — 클래스 없음

```
0: aload_0
1: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/npc/Villager;
4: invokevirtual #343                // Method net/minecraft/world/entity/npc/Villager.getGossips:()Lnet/minecraft/world/entity/ai/gossip/GossipContainer;
7: getfield      #346                // Field net/minecraft/world/entity/ai/gossip/GossipContainer.gossips:Ljava/util/Map;
10: aload_1
11: invokeinterface #196,  2          // InterfaceMethod java/util/Map.get:(Ljava/lang/Object;)Ljava/lang/Object;
16: checkcast     #26                 // class net/minecraft/world/entity/ai/gossip/GossipContainer$EntityGossips
19: astore_2
20: aload_2
21: ifnonnull     42
24: new           #348                // class com/destroystokyo/paper/entity/villager/Reputation
27: dup
28: new           #350                // class java/util/EnumMap
31: dup
32: ldc_w         #352                // class com/destroystokyo/paper/entity/villager/ReputationType
35: invokespecial #355                // Method java/util/EnumMap."<init>":(Ljava/lang/Class;)V
38: invokespecial #358                // Method com/destroystokyo/paper/entity/villager/Reputation."<init>":(Ljava/util/Map;)V
41: areturn
42: aload_2
43: invokevirtual #362                // Method net/minecraft/world/entity/ai/gossip/GossipContainer$EntityGossips.getPaperReputation:()Lcom/destroystokyo/paper/entity/villager/Reputation;
46: areturn
```

## getReputations()Ljava/util/Map;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVillager`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVillager.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/npc/Villager.getGossips()Lnet/minecraft/world/entity/ai/gossip/GossipContainer;` — 없음

```
0: aload_0
1: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/npc/Villager;
4: invokevirtual #343                // Method net/minecraft/world/entity/npc/Villager.getGossips:()Lnet/minecraft/world/entity/ai/gossip/GossipContainer;
7: getfield      #346                // Field net/minecraft/world/entity/ai/gossip/GossipContainer.gossips:Ljava/util/Map;
10: invokeinterface #373,  1          // InterfaceMethod java/util/Map.entrySet:()Ljava/util/Set;
15: invokeinterface #379,  1          // InterfaceMethod java/util/Set.stream:()Ljava/util/stream/Stream;
20: invokedynamic #398,  0            // InvokeDynamic #0:apply:()Ljava/util/function/Function;
25: invokedynamic #405,  0            // InvokeDynamic #1:apply:()Ljava/util/function/Function;
30: invokestatic  #411                // Method java/util/stream/Collectors.toMap:(Ljava/util/function/Function;Ljava/util/function/Function;)Ljava/util/stream/Collector;
33: invokeinterface #417,  2          // InterfaceMethod java/util/stream/Stream.collect:(Ljava/util/stream/Collector;)Ljava/lang/Object;
38: checkcast     #33                 // class java/util/Map
41: areturn
```

## getRestocksToday()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVillager`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVillager.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/npc/Villager;
4: getfield      #220                // Field net/minecraft/world/entity/npc/Villager.numberOfRestocksToday:I
7: ireturn
```

## increaseLevel(I)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVillager`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVillager.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/npc/Villager.getVillagerData()Lnet/minecraft/world/entity/npc/VillagerData;` — 없음
  - `net/minecraft/world/entity/npc/VillagerData.getProfession()Lnet/minecraft/world/entity/npc/VillagerProfession;` — 구현
  - `net/minecraft/world/entity/npc/VillagerData.setLevel(I)Lnet/minecraft/world/entity/npc/VillagerData;` — 구현
  - `net/minecraft/world/entity/npc/Villager.setVillagerData(Lnet/minecraft/world/entity/npc/VillagerData;)V` — 없음
  - `net/minecraft/world/entity/npc/Villager.increaseMerchantCareer()V` — 없음

```
0: iload_1
1: ifle          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #170                // String Level earned must be positive
11: invokestatic  #102                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #172                // Method getVillagerLevel:()I
18: iload_1
19: iadd
20: istore_2
21: iconst_1
22: iload_2
23: if_icmpgt     35
26: iload_2
27: iconst_5
28: if_icmpgt     35
31: iconst_1
32: goto          36
35: iconst_0
36: ldc           #174                // String Final level reached after the donation (%d) must be between [%d, %d]
38: iconst_3
39: anewarray     #176                // class java/lang/Object
42: dup
43: iconst_0
44: iload_2
45: invokestatic  #182                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
48: aastore
49: dup
50: iconst_1
51: iconst_1
52: invokestatic  #182                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
55: aastore
56: dup
57: iconst_2
58: iconst_5
59: invokestatic  #182                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
62: aastore
63: invokevirtual #188                // Method java/lang/String.formatted:([Ljava/lang/Object;)Ljava/lang/String;
66: invokestatic  #102                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
69: getstatic     #192                // Field net/minecraft/world/entity/npc/VillagerTrades.TRADES:Ljava/util/Map;
72: aload_0
73: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/npc/Villager;
76: invokevirtual #83                 // Method net/minecraft/world/entity/npc/Villager.getVillagerData:()Lnet/minecraft/world/entity/npc/VillagerData;
79: invokevirtual #88                 // Method net/minecraft/world/entity/npc/VillagerData.getProfession:()Lnet/minecraft/world/entity/npc/VillagerProfession;
82: invokeinterface #196,  2          // InterfaceMethod java/util/Map.get:(Ljava/lang/Object;)Ljava/lang/Object;
87: checkcast     #198                // class it/unimi/dsi/fastutil/ints/Int2ObjectMap
90: astore_3
91: aload_3
92: ifnull        104
95: aload_3
96: invokeinterface #202,  1          // InterfaceMethod it/unimi/dsi/fastutil/ints/Int2ObjectMap.isEmpty:()Z
101: ifeq          124
104: aload_0
105: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/npc/Villager;
108: aload_0
109: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/npc/Villager;
112: invokevirtual #83                 // Method net/minecraft/world/entity/npc/Villager.getVillagerData:()Lnet/minecraft/world/entity/npc/VillagerData;
115: iload_2
116: invokevirtual #153                // Method net/minecraft/world/entity/npc/VillagerData.setLevel:(I)Lnet/minecraft/world/entity/npc/VillagerData;
119: invokevirtual #113                // Method net/minecraft/world/entity/npc/Villager.setVillagerData:(Lnet/minecraft/world/entity/npc/VillagerData;)V
122: iconst_0
123: ireturn
124: iload_1
125: ifle          141
128: aload_0
129: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/npc/Villager;
132: invokevirtual #205                // Method net/minecraft/world/entity/npc/Villager.increaseMerchantCareer:()V
135: iinc          1, -1
138: goto          124
141: iconst_1
142: ireturn
```

## setReputation(Ljava/util/UUID;Lcom/destroystokyo/paper/entity/villager/Reputation;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVillager`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVillager.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/npc/Villager.getGossips()Lnet/minecraft/world/entity/ai/gossip/GossipContainer;` — 없음
  - `net/minecraft/world/entity/ai/gossip/GossipContainer$EntityGossips.assignFromPaperReputation(Lcom/destroystokyo/paper/entity/villager/Reputation;)V` — 클래스 없음

```
0: aload_0
1: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/npc/Villager;
4: invokevirtual #343                // Method net/minecraft/world/entity/npc/Villager.getGossips:()Lnet/minecraft/world/entity/ai/gossip/GossipContainer;
7: getfield      #346                // Field net/minecraft/world/entity/ai/gossip/GossipContainer.gossips:Ljava/util/Map;
10: aload_1
11: invokedynamic #426,  0            // InvokeDynamic #2:apply:()Ljava/util/function/Function;
16: invokeinterface #430,  3          // InterfaceMethod java/util/Map.computeIfAbsent:(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;
21: checkcast     #26                 // class net/minecraft/world/entity/ai/gossip/GossipContainer$EntityGossips
24: astore_3
25: aload_3
26: aload_2
27: invokevirtual #434                // Method net/minecraft/world/entity/ai/gossip/GossipContainer$EntityGossips.assignFromPaperReputation:(Lcom/destroystokyo/paper/entity/villager/Reputation;)V
30: return
```

## setReputations(Ljava/util/Map;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVillager`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVillager.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: invokeinterface #373,  1          // InterfaceMethod java/util/Map.entrySet:()Ljava/util/Set;
6: invokeinterface #443,  1          // InterfaceMethod java/util/Set.iterator:()Ljava/util/Iterator;
11: astore_2
12: aload_2
13: invokeinterface #448,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
18: ifeq          56
21: aload_2
22: invokeinterface #451,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
27: checkcast     #31                 // class java/util/Map$Entry
30: astore_3
31: aload_0
32: aload_3
33: invokeinterface #384,  1          // InterfaceMethod java/util/Map$Entry.getKey:()Ljava/lang/Object;
38: checkcast     #453                // class java/util/UUID
41: aload_3
42: invokeinterface #456,  1          // InterfaceMethod java/util/Map$Entry.getValue:()Ljava/lang/Object;
47: checkcast     #348                // class com/destroystokyo/paper/entity/villager/Reputation
50: invokevirtual #458                // Method setReputation:(Ljava/util/UUID;Lcom/destroystokyo/paper/entity/villager/Reputation;)V
53: goto          12
56: return
```

## setRestocksToday(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVillager`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVillager.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/npc/Villager;
4: iload_1
5: putfield      #220                // Field net/minecraft/world/entity/npc/Villager.numberOfRestocksToday:I
8: return
```

## shakeHead()V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVillager`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVillager.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/npc/Villager.setUnhappy()V` — 없음

```
0: aload_0
1: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/npc/Villager;
4: invokevirtual #304                // Method net/minecraft/world/entity/npc/Villager.setUnhappy:()V
7: return
```

## sleep(Lorg/bukkit/Location;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVillager`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVillager.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/npc/Villager.level()Lnet/minecraft/world/level/Level;` — 없음
  - `net/minecraft/world/level/Level.getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;` — 구현
  - `net/minecraft/world/level/block/state/BlockState.getBlock()Lnet/minecraft/world/level/block/Block;` — 없음
  - `net/minecraft/world/entity/npc/Villager.startSleeping(Lnet/minecraft/core/BlockPos;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #226                // String Location cannot be null
11: invokestatic  #102                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_1
15: invokevirtual #232                // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
18: ifnull        25
21: iconst_1
22: goto          26
25: iconst_0
26: ldc           #234                // String Location needs to be in a world
28: invokestatic  #102                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
31: aload_1
32: invokevirtual #232                // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
35: aload_0
36: invokevirtual #235                // Method getWorld:()Lorg/bukkit/World;
39: invokeinterface #241,  2          // InterfaceMethod org/bukkit/World.equals:(Ljava/lang/Object;)Z
44: ldc           #243                // String Cannot sleep across worlds
46: invokestatic  #102                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
49: aload_0
50: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/npc/Villager;
53: getfield      #249                // Field net/minecraft/world/entity/Entity.generation:Z
56: ifne          63
59: iconst_1
60: goto          64
63: iconst_0
64: ldc           #251                // String Cannot sleep during world generation
66: invokestatic  #254                // Method com/google/common/base/Preconditions.checkState:(ZLjava/lang/Object;)V
69: aload_1
70: invokestatic  #260                // Method org/bukkit/craftbukkit/util/CraftLocation.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
73: astore_2
74: aload_0
75: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/npc/Villager;
78: invokevirtual #263                // Method net/minecraft/world/entity/npc/Villager.level:()Lnet/minecraft/world/level/Level;
81: aload_2
82: invokevirtual #269                // Method net/minecraft/world/level/Level.getBlockState:(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;
85: astore_3
86: aload_3
87: invokevirtual #275                // Method net/minecraft/world/level/block/state/BlockState.getBlock:()Lnet/minecraft/world/level/block/Block;
90: instanceof    #277                // class net/minecraft/world/level/block/BedBlock
93: ifne          98
96: iconst_0
97: ireturn
98: aload_0
99: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/npc/Villager;
102: aload_2
103: invokevirtual #283                // Method net/minecraft/world/entity/npc/Villager.startSleeping:(Lnet/minecraft/core/BlockPos;)V
106: iconst_1
107: ireturn
```

## wakeup()V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVillager`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVillager.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/npc/Villager.stopSleeping()V` — 없음

```
0: aload_0
1: invokevirtual #293                // Method isSleeping:()Z
4: ldc_w         #295                // String Cannot wakeup if not sleeping
7: invokestatic  #254                // Method com/google/common/base/Preconditions.checkState:(ZLjava/lang/Object;)V
10: aload_0
11: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/npc/Villager;
14: getfield      #249                // Field net/minecraft/world/entity/Entity.generation:Z
17: ifne          24
20: iconst_1
21: goto          25
24: iconst_0
25: ldc_w         #297                // String Cannot wakeup during world generation
28: invokestatic  #254                // Method com/google/common/base/Preconditions.checkState:(ZLjava/lang/Object;)V
31: aload_0
32: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/npc/Villager;
35: invokevirtual #300                // Method net/minecraft/world/entity/npc/Villager.stopSleeping:()V
38: return
```

## zombify()Lorg/bukkit/entity/ZombieVillager;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVillager`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVillager.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/npc/Villager.level()Lnet/minecraft/world/level/Level;` — 없음
  - `net/minecraft/world/level/Level.getMinecraftWorld()Lnet/minecraft/server/level/ServerLevel;` — 없음
  - `net/minecraft/world/entity/npc/Villager.blockPosition()Lnet/minecraft/core/BlockPos;` — 없음
  - `net/minecraft/world/entity/monster/Zombie.zombifyVillager(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/npc/Villager;Lnet/minecraft/core/BlockPos;ZLorg/bukkit/event/entity/CreatureSpawnEvent$SpawnReason;)Lnet/minecraft/world/entity/monster/ZombieVillager;` — 없음
  - `net/minecraft/world/entity/monster/ZombieVillager.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 없음

```
0: aload_0
1: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/npc/Villager;
4: invokevirtual #263                // Method net/minecraft/world/entity/npc/Villager.level:()Lnet/minecraft/world/level/Level;
7: invokevirtual #310                // Method net/minecraft/world/level/Level.getMinecraftWorld:()Lnet/minecraft/server/level/ServerLevel;
10: aload_0
11: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/npc/Villager;
14: aload_0
15: invokevirtual #72                 // Method getHandle:()Lnet/minecraft/world/entity/npc/Villager;
18: invokevirtual #314                // Method net/minecraft/world/entity/npc/Villager.blockPosition:()Lnet/minecraft/core/BlockPos;
21: aload_0
22: invokevirtual #317                // Method isSilent:()Z
25: getstatic     #321                // Field org/bukkit/event/entity/CreatureSpawnEvent$SpawnReason.CUSTOM:Lorg/bukkit/event/entity/CreatureSpawnEvent$SpawnReason;
28: invokestatic  #327                // Method net/minecraft/world/entity/monster/Zombie.zombifyVillager:(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/npc/Villager;Lnet/minecraft/core/BlockPos;ZLorg/bukkit/event/entity/CreatureSpawnEvent$SpawnReason;)Lnet/minecraft/world/entity/monster/ZombieVillager;
31: astore_1
32: aload_1
33: ifnull        46
36: aload_1
37: invokevirtual #333                // Method net/minecraft/world/entity/monster/ZombieVillager.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
40: checkcast     #335                // class org/bukkit/entity/ZombieVillager
43: goto          47
46: aconst_null
47: areturn
```

