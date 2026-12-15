# org.bukkit.block.TrialSpawner

빠진 추상 멤버 16개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getCooldownLength()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftTrialSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftTrialSpawner.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/trialspawner/TrialSpawner.getTargetCooldownLength()I` — 없음

```
0: aload_0
1: invokevirtual #39                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #25                 // class net/minecraft/world/level/block/entity/TrialSpawnerBlockEntity
7: getfield      #68                 // Field net/minecraft/world/level/block/entity/TrialSpawnerBlockEntity.trialSpawner:Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawner;
10: invokevirtual #71                 // Method net/minecraft/world/level/block/entity/trialspawner/TrialSpawner.getTargetCooldownLength:()I
13: ireturn
```

## getNormalConfiguration()Lorg/bukkit/spawner/TrialSpawnerConfiguration;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftTrialSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftTrialSpawner.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #44                 // Field normalConfig:Lorg/bukkit/craftbukkit/block/CraftTrialSpawnerConfiguration;
4: areturn
```

## getOminousConfiguration()Lorg/bukkit/spawner/TrialSpawnerConfiguration;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftTrialSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftTrialSpawner.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #49                 // Field ominousConfig:Lorg/bukkit/craftbukkit/block/CraftTrialSpawnerConfiguration;
4: areturn
```

## getRequiredPlayerRange()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftTrialSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftTrialSpawner.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/trialspawner/TrialSpawner.getRequiredPlayerRange()I` — 없음

```
0: aload_0
1: invokevirtual #39                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #25                 // class net/minecraft/world/level/block/entity/TrialSpawnerBlockEntity
7: getfield      #68                 // Field net/minecraft/world/level/block/entity/TrialSpawnerBlockEntity.trialSpawner:Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawner;
10: invokevirtual #81                 // Method net/minecraft/world/level/block/entity/trialspawner/TrialSpawner.getRequiredPlayerRange:()I
13: ireturn
```

## getTrackedEntities()Ljava/util/Collection;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftTrialSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftTrialSpawner.java`
- 부르는 NMS 메서드: 없음

```
0: invokestatic  #92                 // Method com/google/common/collect/ImmutableSet.builder:()Lcom/google/common/collect/ImmutableSet$Builder;
3: astore_1
4: aload_0
5: invokevirtual #96                 // Method getTrialData:()Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawnerData;
8: getfield      #174                // Field net/minecraft/world/level/block/entity/trialspawner/TrialSpawnerData.currentMobs:Ljava/util/Set;
11: invokeinterface #108,  1          // InterfaceMethod java/util/Set.iterator:()Ljava/util/Iterator;
16: astore_2
17: aload_2
18: invokeinterface #114,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
23: ifeq          57
26: aload_2
27: invokeinterface #118,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
32: checkcast     #120                // class java/util/UUID
35: astore_3
36: aload_3
37: invokestatic  #178                // Method org/bukkit/Bukkit.getEntity:(Ljava/util/UUID;)Lorg/bukkit/entity/Entity;
40: astore        4
42: aload         4
44: ifnull        54
47: aload_1
48: aload         4
50: invokevirtual #130                // Method com/google/common/collect/ImmutableSet$Builder.add:(Ljava/lang/Object;)Lcom/google/common/collect/ImmutableSet$Builder;
53: pop
54: goto          17
57: aload_1
58: invokevirtual #134                // Method com/google/common/collect/ImmutableSet$Builder.build:()Lcom/google/common/collect/ImmutableSet;
61: areturn
```

## getTrackedPlayers()Ljava/util/Collection;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftTrialSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftTrialSpawner.java`
- 부르는 NMS 메서드: 없음

```
0: invokestatic  #92                 // Method com/google/common/collect/ImmutableSet.builder:()Lcom/google/common/collect/ImmutableSet$Builder;
3: astore_1
4: aload_0
5: invokevirtual #96                 // Method getTrialData:()Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawnerData;
8: getfield      #102                // Field net/minecraft/world/level/block/entity/trialspawner/TrialSpawnerData.detectedPlayers:Ljava/util/Set;
11: invokeinterface #108,  1          // InterfaceMethod java/util/Set.iterator:()Ljava/util/Iterator;
16: astore_2
17: aload_2
18: invokeinterface #114,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
23: ifeq          57
26: aload_2
27: invokeinterface #118,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
32: checkcast     #120                // class java/util/UUID
35: astore_3
36: aload_3
37: invokestatic  #126                // Method org/bukkit/Bukkit.getPlayer:(Ljava/util/UUID;)Lorg/bukkit/entity/Player;
40: astore        4
42: aload         4
44: ifnull        54
47: aload_1
48: aload         4
50: invokevirtual #130                // Method com/google/common/collect/ImmutableSet$Builder.add:(Ljava/lang/Object;)Lcom/google/common/collect/ImmutableSet$Builder;
53: pop
54: goto          17
57: aload_1
58: invokevirtual #134                // Method com/google/common/collect/ImmutableSet$Builder.build:()Lcom/google/common/collect/ImmutableSet;
61: areturn
```

## isOminous()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftTrialSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftTrialSpawner.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/state/BlockState.getValue(Lnet/minecraft/world/level/block/state/properties/Property;)Ljava/lang/Comparable;` — 없음

```
0: aload_0
1: invokevirtual #197                // Method getHandle:()Lnet/minecraft/world/level/block/state/BlockState;
4: getstatic     #203                // Field net/minecraft/world/level/block/TrialSpawnerBlock.OMINOUS:Lnet/minecraft/world/level/block/state/properties/BooleanProperty;
7: invokevirtual #209                // Method net/minecraft/world/level/block/state/BlockState.getValue:(Lnet/minecraft/world/level/block/state/properties/Property;)Ljava/lang/Comparable;
10: checkcast     #211                // class java/lang/Boolean
13: invokevirtual #214                // Method java/lang/Boolean.booleanValue:()Z
16: ireturn
```

## isTrackingEntity(Lorg/bukkit/entity/Entity;)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftTrialSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftTrialSpawner.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #186                // String Entity cannot be null
11: invokestatic  #151                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #96                 // Method getTrialData:()Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawnerData;
18: getfield      #174                // Field net/minecraft/world/level/block/entity/trialspawner/TrialSpawnerData.currentMobs:Ljava/util/Set;
21: aload_1
22: invokeinterface #189,  1          // InterfaceMethod org/bukkit/entity/Entity.getUniqueId:()Ljava/util/UUID;
27: invokeinterface #161,  2          // InterfaceMethod java/util/Set.contains:(Ljava/lang/Object;)Z
32: ireturn
```

## isTrackingPlayer(Lorg/bukkit/entity/Player;)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftTrialSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftTrialSpawner.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #145                // String Player cannot be null
11: invokestatic  #151                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #96                 // Method getTrialData:()Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawnerData;
18: getfield      #102                // Field net/minecraft/world/level/block/entity/trialspawner/TrialSpawnerData.detectedPlayers:Ljava/util/Set;
21: aload_1
22: invokeinterface #157,  1          // InterfaceMethod org/bukkit/entity/Player.getUniqueId:()Ljava/util/UUID;
27: invokeinterface #161,  2          // InterfaceMethod java/util/Set.contains:(Ljava/lang/Object;)Z
32: ireturn
```

## setCooldownLength(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftTrialSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftTrialSpawner.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #25                 // class net/minecraft/world/level/block/entity/TrialSpawnerBlockEntity
7: getfield      #68                 // Field net/minecraft/world/level/block/entity/TrialSpawnerBlockEntity.trialSpawner:Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawner;
10: iload_1
11: putfield      #77                 // Field net/minecraft/world/level/block/entity/trialspawner/TrialSpawner.targetCooldownLength:I
14: return
```

## setOminous(Z)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftTrialSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftTrialSpawner.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/state/BlockState.setValue(Lnet/minecraft/world/level/block/state/properties/Property;Ljava/lang/Comparable;)Ljava/lang/Object;` — 없음

```
0: aload_0
1: invokevirtual #39                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #25                 // class net/minecraft/world/level/block/entity/TrialSpawnerBlockEntity
7: getfield      #68                 // Field net/minecraft/world/level/block/entity/TrialSpawnerBlockEntity.trialSpawner:Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawner;
10: iload_1
11: putfield      #219                // Field net/minecraft/world/level/block/entity/trialspawner/TrialSpawner.isOminous:Z
14: iload_1
15: ifeq          40
18: aload_0
19: aload_0
20: invokevirtual #197                // Method getHandle:()Lnet/minecraft/world/level/block/state/BlockState;
23: getstatic     #203                // Field net/minecraft/world/level/block/TrialSpawnerBlock.OMINOUS:Lnet/minecraft/world/level/block/state/properties/BooleanProperty;
26: iconst_1
27: invokestatic  #223                // Method java/lang/Boolean.valueOf:(Z)Ljava/lang/Boolean;
30: invokevirtual #227                // Method net/minecraft/world/level/block/state/BlockState.setValue:(Lnet/minecraft/world/level/block/state/properties/Property;Ljava/lang/Comparable;)Ljava/lang/Object;
33: checkcast     #205                // class net/minecraft/world/level/block/state/BlockState
36: invokevirtual #231                // Method setData:(Lnet/minecraft/world/level/block/state/BlockState;)V
39: return
40: aload_0
41: aload_0
42: invokevirtual #197                // Method getHandle:()Lnet/minecraft/world/level/block/state/BlockState;
45: getstatic     #203                // Field net/minecraft/world/level/block/TrialSpawnerBlock.OMINOUS:Lnet/minecraft/world/level/block/state/properties/BooleanProperty;
48: iconst_0
49: invokestatic  #223                // Method java/lang/Boolean.valueOf:(Z)Ljava/lang/Boolean;
52: invokevirtual #227                // Method net/minecraft/world/level/block/state/BlockState.setValue:(Lnet/minecraft/world/level/block/state/properties/Property;Ljava/lang/Comparable;)Ljava/lang/Object;
55: checkcast     #205                // class net/minecraft/world/level/block/state/BlockState
58: invokevirtual #231                // Method setData:(Lnet/minecraft/world/level/block/state/BlockState;)V
61: return
```

## setRequiredPlayerRange(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftTrialSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftTrialSpawner.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #25                 // class net/minecraft/world/level/block/entity/TrialSpawnerBlockEntity
7: getfield      #68                 // Field net/minecraft/world/level/block/entity/TrialSpawnerBlockEntity.trialSpawner:Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawner;
10: iload_1
11: putfield      #85                 // Field net/minecraft/world/level/block/entity/trialspawner/TrialSpawner.requiredPlayerRange:I
14: return
```

## startTrackingEntity(Lorg/bukkit/entity/Entity;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftTrialSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftTrialSpawner.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #186                // String Entity cannot be null
11: invokestatic  #151                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #96                 // Method getTrialData:()Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawnerData;
18: getfield      #174                // Field net/minecraft/world/level/block/entity/trialspawner/TrialSpawnerData.currentMobs:Ljava/util/Set;
21: aload_1
22: invokeinterface #189,  1          // InterfaceMethod org/bukkit/entity/Entity.getUniqueId:()Ljava/util/UUID;
27: invokeinterface #165,  2          // InterfaceMethod java/util/Set.add:(Ljava/lang/Object;)Z
32: pop
33: return
```

## startTrackingPlayer(Lorg/bukkit/entity/Player;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftTrialSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftTrialSpawner.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #145                // String Player cannot be null
11: invokestatic  #151                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #96                 // Method getTrialData:()Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawnerData;
18: getfield      #102                // Field net/minecraft/world/level/block/entity/trialspawner/TrialSpawnerData.detectedPlayers:Ljava/util/Set;
21: aload_1
22: invokeinterface #157,  1          // InterfaceMethod org/bukkit/entity/Player.getUniqueId:()Ljava/util/UUID;
27: invokeinterface #165,  2          // InterfaceMethod java/util/Set.add:(Ljava/lang/Object;)Z
32: pop
33: return
```

## stopTrackingEntity(Lorg/bukkit/entity/Entity;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftTrialSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftTrialSpawner.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #186                // String Entity cannot be null
11: invokestatic  #151                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #96                 // Method getTrialData:()Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawnerData;
18: getfield      #174                // Field net/minecraft/world/level/block/entity/trialspawner/TrialSpawnerData.currentMobs:Ljava/util/Set;
21: aload_1
22: invokeinterface #189,  1          // InterfaceMethod org/bukkit/entity/Entity.getUniqueId:()Ljava/util/UUID;
27: invokeinterface #169,  2          // InterfaceMethod java/util/Set.remove:(Ljava/lang/Object;)Z
32: pop
33: return
```

## stopTrackingPlayer(Lorg/bukkit/entity/Player;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftTrialSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftTrialSpawner.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #145                // String Player cannot be null
11: invokestatic  #151                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #96                 // Method getTrialData:()Lnet/minecraft/world/level/block/entity/trialspawner/TrialSpawnerData;
18: getfield      #102                // Field net/minecraft/world/level/block/entity/trialspawner/TrialSpawnerData.detectedPlayers:Ljava/util/Set;
21: aload_1
22: invokeinterface #157,  1          // InterfaceMethod org/bukkit/entity/Player.getUniqueId:()Ljava/util/UUID;
27: invokeinterface #169,  2          // InterfaceMethod java/util/Set.remove:(Ljava/lang/Object;)Z
32: pop
33: return
```

