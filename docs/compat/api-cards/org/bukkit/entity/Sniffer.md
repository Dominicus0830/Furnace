# org.bukkit.entity.Sniffer

빠진 추상 멤버 7개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## addExploredLocation(Lorg/bukkit/Location;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSniffer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSniffer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/sniffer/Sniffer.storeExploredPosition(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/entity/animal/sniffer/Sniffer;` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #91                 // String location cannot be null
11: invokestatic  #97                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_1
15: invokevirtual #109                // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
18: aload_0
19: invokevirtual #176                // Method getWorld:()Lorg/bukkit/World;
22: if_acmpeq     26
25: return
26: aload_0
27: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/sniffer/Sniffer;
30: aload_1
31: invokestatic  #103                // Method org/bukkit/craftbukkit/util/CraftLocation.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
34: invokevirtual #180                // Method net/minecraft/world/entity/animal/sniffer/Sniffer.storeExploredPosition:(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/entity/animal/sniffer/Sniffer;
37: pop
38: return
```

## canDig()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSniffer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSniffer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/sniffer/Sniffer.canDig()Z` — 없음

```
0: aload_0
1: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/sniffer/Sniffer;
4: invokevirtual #228                // Method net/minecraft/world/entity/animal/sniffer/Sniffer.canDig:()Z
7: ireturn
```

## findPossibleDigLocation()Lorg/bukkit/Location;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSniffer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSniffer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/sniffer/Sniffer.calculateDigPosition()Ljava/util/Optional;` — 없음

```
0: aload_0
1: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/sniffer/Sniffer;
4: invokevirtual #209                // Method net/minecraft/world/entity/animal/sniffer/Sniffer.calculateDigPosition:()Ljava/util/Optional;
7: aload_0
8: invokedynamic #216,  0            // InvokeDynamic #2:apply:(Lorg/bukkit/craftbukkit/entity/CraftSniffer;)Ljava/util/function/Function;
13: invokevirtual #221                // Method java/util/Optional.map:(Ljava/util/function/Function;)Ljava/util/Optional;
16: aconst_null
17: invokevirtual #224                // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
20: checkcast     #105                // class org/bukkit/Location
23: areturn
```

## getExploredLocations()Ljava/util/Collection;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSniffer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSniffer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/sniffer/Sniffer.getExploredPositions()Ljava/util/stream/Stream;` — 없음

```
0: aload_0
1: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/sniffer/Sniffer;
4: invokevirtual #50                 // Method net/minecraft/world/entity/animal/sniffer/Sniffer.getExploredPositions:()Ljava/util/stream/Stream;
7: aload_0
8: invokedynamic #69,  0             // InvokeDynamic #0:apply:(Lorg/bukkit/craftbukkit/entity/CraftSniffer;)Ljava/util/function/Function;
13: invokeinterface #75,  2           // InterfaceMethod java/util/stream/Stream.map:(Ljava/util/function/Function;)Ljava/util/stream/Stream;
18: invokestatic  #81                 // Method java/util/stream/Collectors.toList:()Ljava/util/stream/Collector;
21: invokeinterface #85,  2           // InterfaceMethod java/util/stream/Stream.collect:(Ljava/util/stream/Collector;)Ljava/lang/Object;
26: checkcast     #87                 // class java/util/Collection
29: areturn
```

## getState()Lorg/bukkit/entity/Sniffer$State;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSniffer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSniffer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/sniffer/Sniffer.getState()Lnet/minecraft/world/entity/animal/sniffer/Sniffer$State;` — 없음

```
0: aload_0
1: aload_0
2: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/sniffer/Sniffer;
5: invokevirtual #185                // Method net/minecraft/world/entity/animal/sniffer/Sniffer.getState:()Lnet/minecraft/world/entity/animal/sniffer/Sniffer$State;
8: invokevirtual #189                // Method stateToBukkit:(Lnet/minecraft/world/entity/animal/sniffer/Sniffer$State;)Lorg/bukkit/entity/Sniffer$State;
11: areturn
```

## removeExploredLocation(Lorg/bukkit/Location;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSniffer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSniffer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/sniffer/Sniffer.level()Lnet/minecraft/world/level/Level;` — 없음
  - `net/minecraft/world/level/Level.dimension()Lnet/minecraft/resources/ResourceKey;` — 구현
  - `net/minecraft/core/GlobalPos.of(Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/GlobalPos;` — 구현
  - `net/minecraft/world/entity/animal/sniffer/Sniffer.getBrain()Lnet/minecraft/world/entity/ai/Brain;` — 없음
  - `net/minecraft/world/entity/animal/sniffer/Sniffer.getExploredPositions()Ljava/util/stream/Stream;` — 없음
  - `net/minecraft/world/entity/ai/Brain.setMemory(Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;Ljava/lang/Object;)V` — 구현

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #91                 // String location cannot be null
11: invokestatic  #97                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_1
15: invokestatic  #103                // Method org/bukkit/craftbukkit/util/CraftLocation.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
18: astore_2
19: aload_1
20: invokevirtual #109                // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
23: ifnull        39
26: aload_1
27: invokevirtual #109                // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
30: checkcast     #111                // class org/bukkit/craftbukkit/CraftWorld
33: invokevirtual #114                // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
36: goto          46
39: aload_0
40: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/sniffer/Sniffer;
43: invokevirtual #120                // Method net/minecraft/world/entity/animal/sniffer/Sniffer.level:()Lnet/minecraft/world/level/Level;
46: astore_3
47: aload_3
48: invokevirtual #126                // Method net/minecraft/world/level/Level.dimension:()Lnet/minecraft/resources/ResourceKey;
51: aload_2
52: invokestatic  #132                // Method net/minecraft/core/GlobalPos.of:(Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/GlobalPos;
55: astore        4
57: aload_0
58: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/sniffer/Sniffer;
61: invokevirtual #136                // Method net/minecraft/world/entity/animal/sniffer/Sniffer.getBrain:()Lnet/minecraft/world/entity/ai/Brain;
64: getstatic     #142                // Field net/minecraft/world/entity/ai/memory/MemoryModuleType.SNIFFER_EXPLORED_POSITIONS:Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;
67: aload_0
68: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/sniffer/Sniffer;
71: invokevirtual #50                 // Method net/minecraft/world/entity/animal/sniffer/Sniffer.getExploredPositions:()Ljava/util/stream/Stream;
74: aload         4
76: invokedynamic #155,  0            // InvokeDynamic #1:test:(Lnet/minecraft/core/GlobalPos;)Ljava/util/function/Predicate;
81: invokeinterface #159,  2          // InterfaceMethod java/util/stream/Stream.filter:(Ljava/util/function/Predicate;)Ljava/util/stream/Stream;
86: invokestatic  #81                 // Method java/util/stream/Collectors.toList:()Ljava/util/stream/Collector;
89: invokeinterface #85,  2           // InterfaceMethod java/util/stream/Stream.collect:(Ljava/util/stream/Collector;)Ljava/lang/Object;
94: checkcast     #161                // class java/util/List
97: invokevirtual #167                // Method net/minecraft/world/entity/ai/Brain.setMemory:(Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;Ljava/lang/Object;)V
100: return
```

## setState(Lorg/bukkit/entity/Sniffer$State;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSniffer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSniffer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/sniffer/Sniffer.transitionTo(Lnet/minecraft/world/entity/animal/sniffer/Sniffer$State;)Lnet/minecraft/world/entity/animal/sniffer/Sniffer;` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #193                // String state cannot be null
11: invokestatic  #97                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/sniffer/Sniffer;
18: aload_0
19: aload_1
20: invokevirtual #197                // Method stateToNMS:(Lorg/bukkit/entity/Sniffer$State;)Lnet/minecraft/world/entity/animal/sniffer/Sniffer$State;
23: invokevirtual #201                // Method net/minecraft/world/entity/animal/sniffer/Sniffer.transitionTo:(Lnet/minecraft/world/entity/animal/sniffer/Sniffer$State;)Lnet/minecraft/world/entity/animal/sniffer/Sniffer;
26: pop
27: return
```

