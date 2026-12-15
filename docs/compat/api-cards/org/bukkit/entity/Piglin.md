# org.bukkit.entity.Piglin

빠진 추상 멤버 13개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## addBarterMaterial(Lorg/bukkit/Material;)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPiglin`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPiglin.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #45                 // String material cannot be null
11: invokestatic  #51                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_1
15: invokestatic  #57                 // Method org/bukkit/craftbukkit/inventory/CraftItemType.bukkitToMinecraft:(Lorg/bukkit/Material;)Lnet/minecraft/world/item/Item;
18: astore_2
19: aload_0
20: invokevirtual #32                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/Piglin;
23: getfield      #61                 // Field net/minecraft/world/entity/monster/piglin/Piglin.allowedBarterItems:Ljava/util/Set;
26: aload_2
27: invokeinterface #67,  2           // InterfaceMethod java/util/Set.add:(Ljava/lang/Object;)Z
32: ireturn
```

## addMaterialOfInterest(Lorg/bukkit/Material;)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPiglin`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPiglin.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #45                 // String material cannot be null
11: invokestatic  #51                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_1
15: invokestatic  #57                 // Method org/bukkit/craftbukkit/inventory/CraftItemType.bukkitToMinecraft:(Lorg/bukkit/Material;)Lnet/minecraft/world/item/Item;
18: astore_2
19: aload_0
20: invokevirtual #32                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/Piglin;
23: getfield      #79                 // Field net/minecraft/world/entity/monster/piglin/Piglin.interestItems:Ljava/util/Set;
26: aload_2
27: invokeinterface #67,  2           // InterfaceMethod java/util/Set.add:(Ljava/lang/Object;)Z
32: ireturn
```

## getBarterList()Ljava/util/Set;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPiglin`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPiglin.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #32                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/Piglin;
4: getfield      #61                 // Field net/minecraft/world/entity/monster/piglin/Piglin.allowedBarterItems:Ljava/util/Set;
7: invokeinterface #87,  1           // InterfaceMethod java/util/Set.stream:()Ljava/util/stream/Stream;
12: invokedynamic #106,  0            // InvokeDynamic #0:apply:()Ljava/util/function/Function;
17: invokeinterface #112,  2          // InterfaceMethod java/util/stream/Stream.map:(Ljava/util/function/Function;)Ljava/util/stream/Stream;
22: invokestatic  #118                // Method java/util/stream/Collectors.toSet:()Ljava/util/stream/Collector;
25: invokeinterface #122,  2          // InterfaceMethod java/util/stream/Stream.collect:(Ljava/util/stream/Collector;)Ljava/lang/Object;
30: checkcast     #63                 // class java/util/Set
33: invokestatic  #128                // Method java/util/Collections.unmodifiableSet:(Ljava/util/Set;)Ljava/util/Set;
36: areturn
```

## getInterestList()Ljava/util/Set;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPiglin`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPiglin.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #32                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/Piglin;
4: getfield      #79                 // Field net/minecraft/world/entity/monster/piglin/Piglin.interestItems:Ljava/util/Set;
7: invokeinterface #87,  1           // InterfaceMethod java/util/Set.stream:()Ljava/util/stream/Stream;
12: invokedynamic #106,  0            // InvokeDynamic #0:apply:()Ljava/util/function/Function;
17: invokeinterface #112,  2          // InterfaceMethod java/util/stream/Stream.map:(Ljava/util/function/Function;)Ljava/util/stream/Stream;
22: invokestatic  #118                // Method java/util/stream/Collectors.toSet:()Ljava/util/stream/Collector;
25: invokeinterface #122,  2          // InterfaceMethod java/util/stream/Stream.collect:(Ljava/util/stream/Collector;)Ljava/lang/Object;
30: checkcast     #63                 // class java/util/Set
33: invokestatic  #128                // Method java/util/Collections.unmodifiableSet:(Ljava/util/Set;)Ljava/util/Set;
36: areturn
```

## isAbleToHunt()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPiglin`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPiglin.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #32                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/Piglin;
4: getfield      #38                 // Field net/minecraft/world/entity/monster/piglin/Piglin.cannotHunt:Z
7: ireturn
```

## isChargingCrossbow()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPiglin`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPiglin.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/piglin/Piglin.isChargingCrossbow()Z` — 없음

```
0: aload_0
1: invokevirtual #32                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/Piglin;
4: invokevirtual #154                // Method net/minecraft/world/entity/monster/piglin/Piglin.isChargingCrossbow:()Z
7: ireturn
```

## isDancing()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPiglin`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPiglin.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/piglin/Piglin.isDancing()Z` — 없음

```
0: aload_0
1: invokevirtual #32                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/Piglin;
4: invokevirtual #199                // Method net/minecraft/world/entity/monster/piglin/Piglin.isDancing:()Z
7: ireturn
```

## removeBarterMaterial(Lorg/bukkit/Material;)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPiglin`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPiglin.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #45                 // String material cannot be null
11: invokestatic  #51                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_1
15: invokestatic  #57                 // Method org/bukkit/craftbukkit/inventory/CraftItemType.bukkitToMinecraft:(Lorg/bukkit/Material;)Lnet/minecraft/world/item/Item;
18: astore_2
19: aload_0
20: invokevirtual #32                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/Piglin;
23: getfield      #61                 // Field net/minecraft/world/entity/monster/piglin/Piglin.allowedBarterItems:Ljava/util/Set;
26: aload_2
27: invokeinterface #75,  2           // InterfaceMethod java/util/Set.remove:(Ljava/lang/Object;)Z
32: ireturn
```

## removeMaterialOfInterest(Lorg/bukkit/Material;)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPiglin`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPiglin.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #45                 // String material cannot be null
11: invokestatic  #51                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_1
15: invokestatic  #57                 // Method org/bukkit/craftbukkit/inventory/CraftItemType.bukkitToMinecraft:(Lorg/bukkit/Material;)Lnet/minecraft/world/item/Item;
18: astore_2
19: aload_0
20: invokevirtual #32                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/Piglin;
23: getfield      #79                 // Field net/minecraft/world/entity/monster/piglin/Piglin.interestItems:Ljava/util/Set;
26: aload_2
27: invokeinterface #75,  2           // InterfaceMethod java/util/Set.remove:(Ljava/lang/Object;)Z
32: ireturn
```

## setChargingCrossbow(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPiglin`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPiglin.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/piglin/Piglin.setChargingCrossbow(Z)V` — 없음

```
0: aload_0
1: invokevirtual #32                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/Piglin;
4: iload_1
5: invokevirtual #150                // Method net/minecraft/world/entity/monster/piglin/Piglin.setChargingCrossbow:(Z)V
8: return
```

## setDancing(J)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPiglin`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPiglin.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/piglin/Piglin.getBrain()Lnet/minecraft/world/entity/ai/Brain;` — 없음
  - `net/minecraft/world/entity/ai/Brain.setMemoryWithExpiry(Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;Ljava/lang/Object;J)V` — 구현
  - `net/minecraft/world/entity/monster/piglin/Piglin.getOnPos()Lnet/minecraft/core/BlockPos;` — 없음

```
0: aload_0
1: invokevirtual #32                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/Piglin;
4: invokevirtual #159                // Method net/minecraft/world/entity/monster/piglin/Piglin.getBrain:()Lnet/minecraft/world/entity/ai/Brain;
7: getstatic     #165                // Field net/minecraft/world/entity/ai/memory/MemoryModuleType.DANCING:Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;
10: iconst_1
11: invokestatic  #171                // Method java/lang/Boolean.valueOf:(Z)Ljava/lang/Boolean;
14: lload_1
15: invokevirtual #194                // Method net/minecraft/world/entity/ai/Brain.setMemoryWithExpiry:(Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;Ljava/lang/Object;J)V
18: aload_0
19: invokevirtual #32                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/Piglin;
22: invokevirtual #159                // Method net/minecraft/world/entity/monster/piglin/Piglin.getBrain:()Lnet/minecraft/world/entity/ai/Brain;
25: getstatic     #180                // Field net/minecraft/world/entity/ai/memory/MemoryModuleType.CELEBRATE_LOCATION:Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;
28: aload_0
29: invokevirtual #32                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/Piglin;
32: invokevirtual #184                // Method net/minecraft/world/entity/monster/piglin/Piglin.getOnPos:()Lnet/minecraft/core/BlockPos;
35: lload_1
36: invokevirtual #194                // Method net/minecraft/world/entity/ai/Brain.setMemoryWithExpiry:(Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;Ljava/lang/Object;J)V
39: return
```

## setDancing(Z)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPiglin`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPiglin.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/piglin/Piglin.getBrain()Lnet/minecraft/world/entity/ai/Brain;` — 없음
  - `net/minecraft/world/entity/ai/Brain.setMemory(Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;Ljava/lang/Object;)V` — 구현
  - `net/minecraft/world/entity/monster/piglin/Piglin.getOnPos()Lnet/minecraft/core/BlockPos;` — 없음
  - `net/minecraft/world/entity/ai/Brain.eraseMemory(Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;)V` — 구현

```
0: iload_1
1: ifeq          44
4: aload_0
5: invokevirtual #32                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/Piglin;
8: invokevirtual #159                // Method net/minecraft/world/entity/monster/piglin/Piglin.getBrain:()Lnet/minecraft/world/entity/ai/Brain;
11: getstatic     #165                // Field net/minecraft/world/entity/ai/memory/MemoryModuleType.DANCING:Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;
14: iconst_1
15: invokestatic  #171                // Method java/lang/Boolean.valueOf:(Z)Ljava/lang/Boolean;
18: invokevirtual #177                // Method net/minecraft/world/entity/ai/Brain.setMemory:(Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;Ljava/lang/Object;)V
21: aload_0
22: invokevirtual #32                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/Piglin;
25: invokevirtual #159                // Method net/minecraft/world/entity/monster/piglin/Piglin.getBrain:()Lnet/minecraft/world/entity/ai/Brain;
28: getstatic     #180                // Field net/minecraft/world/entity/ai/memory/MemoryModuleType.CELEBRATE_LOCATION:Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;
31: aload_0
32: invokevirtual #32                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/Piglin;
35: invokevirtual #184                // Method net/minecraft/world/entity/monster/piglin/Piglin.getOnPos:()Lnet/minecraft/core/BlockPos;
38: invokevirtual #177                // Method net/minecraft/world/entity/ai/Brain.setMemory:(Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;Ljava/lang/Object;)V
41: goto          70
44: aload_0
45: invokevirtual #32                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/Piglin;
48: invokevirtual #159                // Method net/minecraft/world/entity/monster/piglin/Piglin.getBrain:()Lnet/minecraft/world/entity/ai/Brain;
51: getstatic     #165                // Field net/minecraft/world/entity/ai/memory/MemoryModuleType.DANCING:Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;
54: invokevirtual #188                // Method net/minecraft/world/entity/ai/Brain.eraseMemory:(Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;)V
57: aload_0
58: invokevirtual #32                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/Piglin;
61: invokevirtual #159                // Method net/minecraft/world/entity/monster/piglin/Piglin.getBrain:()Lnet/minecraft/world/entity/ai/Brain;
64: getstatic     #180                // Field net/minecraft/world/entity/ai/memory/MemoryModuleType.CELEBRATE_LOCATION:Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;
67: invokevirtual #188                // Method net/minecraft/world/entity/ai/Brain.eraseMemory:(Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;)V
70: return
```

## setIsAbleToHunt(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPiglin`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPiglin.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #32                 // Method getHandle:()Lnet/minecraft/world/entity/monster/piglin/Piglin;
4: iload_1
5: putfield      #38                 // Field net/minecraft/world/entity/monster/piglin/Piglin.cannotHunt:Z
8: return
```

