# org.bukkit.block.Conduit

빠진 추상 멤버 9개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getFrameBlockCount()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftConduit`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftConduit.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #37                 // Method ensureNoWorldGeneration:()V
4: aload_0
5: invokevirtual #41                 // Method getTileEntityFromWorld:()Lnet/minecraft/world/level/block/entity/BlockEntity;
8: checkcast     #43                 // class net/minecraft/world/level/block/entity/ConduitBlockEntity
11: astore_1
12: aload_1
13: ifnull        28
16: aload_1
17: getfield      #60                 // Field net/minecraft/world/level/block/entity/ConduitBlockEntity.effectBlocks:Ljava/util/List;
20: invokeinterface #103,  1          // InterfaceMethod java/util/List.size:()I
25: goto          29
28: iconst_0
29: ireturn
```

## getFrameBlocks()Ljava/util/Collection;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftConduit`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftConduit.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #37                 // Method ensureNoWorldGeneration:()V
4: new           #54                 // class java/util/ArrayList
7: dup
8: invokespecial #56                 // Method java/util/ArrayList."<init>":()V
11: astore_1
12: aload_0
13: invokevirtual #41                 // Method getTileEntityFromWorld:()Lnet/minecraft/world/level/block/entity/BlockEntity;
16: checkcast     #43                 // class net/minecraft/world/level/block/entity/ConduitBlockEntity
19: astore_2
20: aload_2
21: ifnull        73
24: aload_2
25: getfield      #60                 // Field net/minecraft/world/level/block/entity/ConduitBlockEntity.effectBlocks:Ljava/util/List;
28: invokeinterface #66,  1           // InterfaceMethod java/util/List.iterator:()Ljava/util/Iterator;
33: astore_3
34: aload_3
35: invokeinterface #73,  1           // InterfaceMethod java/util/Iterator.hasNext:()Z
40: ifeq          73
43: aload_3
44: invokeinterface #77,  1           // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
49: checkcast     #79                 // class net/minecraft/core/BlockPos
52: astore        4
54: aload_1
55: aload_0
56: invokevirtual #83                 // Method getWorldHandle:()Lnet/minecraft/world/level/LevelAccessor;
59: aload         4
61: invokestatic  #89                 // Method org/bukkit/craftbukkit/block/CraftBlock.at:(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;)Lorg/bukkit/craftbukkit/block/CraftBlock;
64: invokeinterface #93,  2           // InterfaceMethod java/util/Collection.add:(Ljava/lang/Object;)Z
69: pop
70: goto          34
73: aload_1
74: areturn
```

## getHuntingArea()Lorg/bukkit/util/BoundingBox;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftConduit`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftConduit.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/ConduitBlockEntity.getDestroyRangeAABB(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/AABB;` — 없음

```
0: aload_0
1: invokevirtual #147                // Method getPosition:()Lnet/minecraft/core/BlockPos;
4: invokestatic  #177                // Method net/minecraft/world/level/block/entity/ConduitBlockEntity.getDestroyRangeAABB:(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/AABB;
7: astore_1
8: new           #179                // class org/bukkit/util/BoundingBox
11: dup
12: aload_1
13: getfield      #185                // Field net/minecraft/world/phys/AABB.minX:D
16: aload_1
17: getfield      #188                // Field net/minecraft/world/phys/AABB.minY:D
20: aload_1
21: getfield      #191                // Field net/minecraft/world/phys/AABB.minZ:D
24: aload_1
25: getfield      #194                // Field net/minecraft/world/phys/AABB.maxX:D
28: aload_1
29: getfield      #197                // Field net/minecraft/world/phys/AABB.maxY:D
32: aload_1
33: getfield      #200                // Field net/minecraft/world/phys/AABB.maxZ:D
36: invokespecial #203                // Method org/bukkit/util/BoundingBox."<init>":(DDDDDD)V
39: areturn
```

## getRange()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftConduit`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftConduit.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/ConduitBlockEntity.getRange(Ljava/util/List;)I` — 없음

```
0: aload_0
1: invokevirtual #37                 // Method ensureNoWorldGeneration:()V
4: aload_0
5: invokevirtual #41                 // Method getTileEntityFromWorld:()Lnet/minecraft/world/level/block/entity/BlockEntity;
8: checkcast     #43                 // class net/minecraft/world/level/block/entity/ConduitBlockEntity
11: astore_1
12: aload_1
13: ifnull        26
16: aload_1
17: getfield      #60                 // Field net/minecraft/world/level/block/entity/ConduitBlockEntity.effectBlocks:Ljava/util/List;
20: invokestatic  #107                // Method net/minecraft/world/level/block/entity/ConduitBlockEntity.getRange:(Ljava/util/List;)I
23: goto          27
26: iconst_0
27: ireturn
```

## getTarget()Lorg/bukkit/entity/LivingEntity;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftConduit`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftConduit.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 구현

```
0: aload_0
1: invokevirtual #41                 // Method getTileEntityFromWorld:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #43                 // class net/minecraft/world/level/block/entity/ConduitBlockEntity
7: astore_1
8: aload_1
9: ifnonnull     14
12: aconst_null
13: areturn
14: aload_1
15: getfield      #113                // Field net/minecraft/world/level/block/entity/ConduitBlockEntity.destroyTarget:Lnet/minecraft/world/entity/LivingEntity;
18: astore_2
19: aload_2
20: ifnull        33
23: aload_2
24: invokevirtual #166                // Method net/minecraft/world/entity/LivingEntity.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
27: checkcast     #121                // class org/bukkit/entity/LivingEntity
30: goto          34
33: aconst_null
34: areturn
```

## hasTarget()Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftConduit`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftConduit.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.isAlive()Z` — 구현

```
0: aload_0
1: invokevirtual #41                 // Method getTileEntityFromWorld:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #43                 // class net/minecraft/world/level/block/entity/ConduitBlockEntity
7: astore_1
8: aload_1
9: ifnull        33
12: aload_1
13: getfield      #113                // Field net/minecraft/world/level/block/entity/ConduitBlockEntity.destroyTarget:Lnet/minecraft/world/entity/LivingEntity;
16: ifnull        33
19: aload_1
20: getfield      #113                // Field net/minecraft/world/level/block/entity/ConduitBlockEntity.destroyTarget:Lnet/minecraft/world/entity/LivingEntity;
23: invokevirtual #171                // Method net/minecraft/world/entity/LivingEntity.isAlive:()Z
26: ifeq          33
29: iconst_1
30: goto          34
33: iconst_0
34: ireturn
```

## isActive()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftConduit`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftConduit.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/ConduitBlockEntity.isActive()Z` — 없음

```
0: aload_0
1: invokevirtual #37                 // Method ensureNoWorldGeneration:()V
4: aload_0
5: invokevirtual #41                 // Method getTileEntityFromWorld:()Lnet/minecraft/world/level/block/entity/BlockEntity;
8: checkcast     #43                 // class net/minecraft/world/level/block/entity/ConduitBlockEntity
11: astore_1
12: aload_1
13: ifnull        27
16: aload_1
17: invokevirtual #45                 // Method net/minecraft/world/level/block/entity/ConduitBlockEntity.isActive:()Z
20: ifeq          27
23: iconst_1
24: goto          28
27: iconst_0
28: ireturn
```

## isHunting()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftConduit`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftConduit.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/ConduitBlockEntity.isHunting()Z` — 없음

```
0: aload_0
1: invokevirtual #37                 // Method ensureNoWorldGeneration:()V
4: aload_0
5: invokevirtual #41                 // Method getTileEntityFromWorld:()Lnet/minecraft/world/level/block/entity/BlockEntity;
8: checkcast     #43                 // class net/minecraft/world/level/block/entity/ConduitBlockEntity
11: astore_1
12: aload_1
13: ifnull        27
16: aload_1
17: invokevirtual #49                 // Method net/minecraft/world/level/block/entity/ConduitBlockEntity.isHunting:()Z
20: ifeq          27
23: iconst_1
24: goto          28
27: iconst_0
28: ireturn
```

## setTarget(Lorg/bukkit/entity/LivingEntity;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftConduit`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftConduit.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getUUID()Ljava/util/UUID;` — 없음
  - `net/minecraft/world/level/block/entity/ConduitBlockEntity.getLevel()Lnet/minecraft/world/level/Level;` — 없음
  - `net/minecraft/world/level/block/entity/ConduitBlockEntity.updateDestroyTarget(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Ljava/util/List;Lnet/minecraft/world/level/block/entity/ConduitBlockEntity;Z)V` — 없음

```
0: aload_0
1: invokevirtual #41                 // Method getTileEntityFromWorld:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #43                 // class net/minecraft/world/level/block/entity/ConduitBlockEntity
7: astore_2
8: aload_2
9: ifnonnull     14
12: iconst_0
13: ireturn
14: aload_2
15: getfield      #113                // Field net/minecraft/world/level/block/entity/ConduitBlockEntity.destroyTarget:Lnet/minecraft/world/entity/LivingEntity;
18: astore_3
19: aload_1
20: ifnonnull     42
23: aload_3
24: ifnonnull     29
27: iconst_0
28: ireturn
29: aload_2
30: aconst_null
31: putfield      #113                // Field net/minecraft/world/level/block/entity/ConduitBlockEntity.destroyTarget:Lnet/minecraft/world/entity/LivingEntity;
34: aload_2
35: aconst_null
36: putfield      #119                // Field net/minecraft/world/level/block/entity/ConduitBlockEntity.destroyTargetUUID:Ljava/util/UUID;
39: goto          85
42: aload_3
43: ifnull        64
46: aload_1
47: invokeinterface #125,  1          // InterfaceMethod org/bukkit/entity/LivingEntity.getUniqueId:()Ljava/util/UUID;
52: aload_3
53: invokevirtual #128                // Method net/minecraft/world/entity/LivingEntity.getUUID:()Ljava/util/UUID;
56: invokevirtual #133                // Method java/util/UUID.equals:(Ljava/lang/Object;)Z
59: ifeq          64
62: iconst_0
63: ireturn
64: aload_2
65: aload_1
66: checkcast     #135                // class org/bukkit/craftbukkit/entity/CraftLivingEntity
69: invokevirtual #139                // Method org/bukkit/craftbukkit/entity/CraftLivingEntity.getHandle:()Lnet/minecraft/world/entity/LivingEntity;
72: putfield      #113                // Field net/minecraft/world/level/block/entity/ConduitBlockEntity.destroyTarget:Lnet/minecraft/world/entity/LivingEntity;
75: aload_2
76: aload_1
77: invokeinterface #125,  1          // InterfaceMethod org/bukkit/entity/LivingEntity.getUniqueId:()Ljava/util/UUID;
82: putfield      #119                // Field net/minecraft/world/level/block/entity/ConduitBlockEntity.destroyTargetUUID:Ljava/util/UUID;
85: aload_2
86: invokevirtual #143                // Method net/minecraft/world/level/block/entity/ConduitBlockEntity.getLevel:()Lnet/minecraft/world/level/Level;
89: aload_0
90: invokevirtual #147                // Method getPosition:()Lnet/minecraft/core/BlockPos;
93: aload_0
94: getfield      #153                // Field org/bukkit/craftbukkit/block/CraftBlockState.data:Lnet/minecraft/world/level/block/state/BlockState;
97: aload_2
98: getfield      #60                 // Field net/minecraft/world/level/block/entity/ConduitBlockEntity.effectBlocks:Ljava/util/List;
101: aload_2
102: iconst_0
103: invokestatic  #157                // Method net/minecraft/world/level/block/entity/ConduitBlockEntity.updateDestroyTarget:(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Ljava/util/List;Lnet/minecraft/world/level/block/entity/ConduitBlockEntity;Z)V
106: iconst_1
107: ireturn
```

