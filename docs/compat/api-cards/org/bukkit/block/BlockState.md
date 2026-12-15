# org.bukkit.block.BlockState

빠진 추상 멤버 9개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## copy()Lorg/bukkit/block/BlockState;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CapturedBlockState`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CapturedBlockState.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #180                // Method copy:()Lorg/bukkit/craftbukkit/block/CapturedBlockState;
4: areturn
```

## copy(Lorg/bukkit/Location;)Lorg/bukkit/block/BlockState;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CapturedBlockState`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CapturedBlockState.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: invokevirtual #177                // Method copy:(Lorg/bukkit/Location;)Lorg/bukkit/craftbukkit/block/CapturedBlockState;
5: areturn
```

## getData()Lorg/bukkit/material/MaterialData;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBlockState`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBlockState.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #73                 // Field data:Lnet/minecraft/world/level/block/state/BlockState;
4: invokestatic  #184                // Method org/bukkit/craftbukkit/util/CraftMagicNumbers.getMaterial:(Lnet/minecraft/world/level/block/state/BlockState;)Lorg/bukkit/material/MaterialData;
7: areturn
```

## getDrops(Lorg/bukkit/inventory/ItemStack;Lorg/bukkit/entity/Entity;)Ljava/util/Collection;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBlockState`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBlockState.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/state/BlockState.requiresCorrectToolForDrops()Z` — 없음
  - `net/minecraft/world/item/ItemStack.isCorrectToolForDrops(Lnet/minecraft/world/level/block/state/BlockState;)Z` — 구현
  - `net/minecraft/server/level/ServerLevel.getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;` — 없음
  - `net/minecraft/world/level/block/Block.getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;` — 없음

```
0: aload_0
1: invokevirtual #138                // Method requirePlaced:()V
4: aload_1
5: invokestatic  #398                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
8: astore_3
9: aload_1
10: ifnull        34
13: aload_0
14: getfield      #73                 // Field data:Lnet/minecraft/world/level/block/state/BlockState;
17: invokevirtual #401                // Method net/minecraft/world/level/block/state/BlockState.requiresCorrectToolForDrops:()Z
20: ifeq          34
23: aload_3
24: aload_0
25: getfield      #73                 // Field data:Lnet/minecraft/world/level/block/state/BlockState;
28: invokevirtual #407                // Method net/minecraft/world/item/ItemStack.isCorrectToolForDrops:(Lnet/minecraft/world/level/block/state/BlockState;)Z
31: ifeq          103
34: aload_0
35: getfield      #73                 // Field data:Lnet/minecraft/world/level/block/state/BlockState;
38: aload_0
39: getfield      #69                 // Field world:Lorg/bukkit/craftbukkit/CraftWorld;
42: invokevirtual #116                // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
45: aload_0
46: getfield      #71                 // Field position:Lnet/minecraft/core/BlockPos;
49: aload_0
50: getfield      #69                 // Field world:Lorg/bukkit/craftbukkit/CraftWorld;
53: invokevirtual #116                // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
56: aload_0
57: getfield      #71                 // Field position:Lnet/minecraft/core/BlockPos;
60: invokevirtual #411                // Method net/minecraft/server/level/ServerLevel.getBlockEntity:(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;
63: aload_2
64: ifnonnull     71
67: aconst_null
68: goto          78
71: aload_2
72: checkcast     #419                // class org/bukkit/craftbukkit/entity/CraftEntity
75: invokevirtual #422                // Method org/bukkit/craftbukkit/entity/CraftEntity.getHandle:()Lnet/minecraft/world/entity/Entity;
78: aload_3
79: invokestatic  #427                // Method net/minecraft/world/level/block/Block.getDrops:(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;
82: invokeinterface #433,  1          // InterfaceMethod java/util/List.stream:()Ljava/util/stream/Stream;
87: invokedynamic #452,  0            // InvokeDynamic #0:apply:()Ljava/util/function/Function;
92: invokeinterface #458,  2          // InterfaceMethod java/util/stream/Stream.map:(Ljava/util/function/Function;)Ljava/util/stream/Stream;
97: invokeinterface #462,  1          // InterfaceMethod java/util/stream/Stream.toList:()Ljava/util/List;
102: areturn
103: invokestatic  #467                // Method java/util/Collections.emptyList:()Ljava/util/List;
106: areturn
```

## getLightLevel()B

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBlockState`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBlockState.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #255                // Method getBlock:()Lorg/bukkit/craftbukkit/block/CraftBlock;
4: invokevirtual #257                // Method org/bukkit/craftbukkit/block/CraftBlock.getLightLevel:()B
7: ireturn
```

## getRawData()B

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBlockState`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBlockState.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #73                 // Field data:Lnet/minecraft/world/level/block/state/BlockState;
4: invokestatic  #289                // Method org/bukkit/craftbukkit/util/CraftMagicNumbers.toLegacyData:(Lnet/minecraft/world/level/block/state/BlockState;)B
7: ireturn
```

## isCollidable()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBlockState`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBlockState.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/state/BlockState.getBlock()Lnet/minecraft/world/level/block/Block;` — 없음

```
0: aload_0
1: getfield      #73                 // Field data:Lnet/minecraft/world/level/block/state/BlockState;
4: invokevirtual #384                // Method net/minecraft/world/level/block/state/BlockState.getBlock:()Lnet/minecraft/world/level/block/Block;
7: getfield      #389                // Field net/minecraft/world/level/block/state/BlockBehaviour.hasCollision:Z
10: ireturn
```

## setData(Lorg/bukkit/material/MaterialData;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBlockState`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBlockState.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #73                 // Field data:Lnet/minecraft/world/level/block/state/BlockState;
4: invokestatic  #184                // Method org/bukkit/craftbukkit/util/CraftMagicNumbers.getMaterial:(Lnet/minecraft/world/level/block/state/BlockState;)Lorg/bukkit/material/MaterialData;
7: invokevirtual #190                // Method org/bukkit/material/MaterialData.getItemType:()Lorg/bukkit/Material;
10: astore_2
11: aload_2
12: ifnull        22
15: aload_2
16: invokevirtual #196                // Method org/bukkit/Material.getData:()Ljava/lang/Class;
19: ifnonnull     33
22: aload_0
23: aload_1
24: invokestatic  #200                // Method org/bukkit/craftbukkit/util/CraftMagicNumbers.getBlock:(Lorg/bukkit/material/MaterialData;)Lnet/minecraft/world/level/block/state/BlockState;
27: putfield      #73                 // Field data:Lnet/minecraft/world/level/block/state/BlockState;
30: goto          85
33: aload_1
34: invokevirtual #203                // Method java/lang/Object.getClass:()Ljava/lang/Class;
37: aload_2
38: invokevirtual #196                // Method org/bukkit/Material.getData:()Ljava/lang/Class;
41: if_acmpeq     53
44: aload_1
45: invokevirtual #203                // Method java/lang/Object.getClass:()Ljava/lang/Class;
48: ldc           #186                // class org/bukkit/material/MaterialData
50: if_acmpne     57
53: iconst_1
54: goto          58
57: iconst_0
58: ldc           #205                // String Provided data is not of type %s, found %s
60: aload_2
61: invokevirtual #196                // Method org/bukkit/Material.getData:()Ljava/lang/Class;
64: invokevirtual #211                // Method java/lang/Class.getName:()Ljava/lang/String;
67: aload_1
68: invokevirtual #203                // Method java/lang/Object.getClass:()Ljava/lang/Class;
71: invokevirtual #211                // Method java/lang/Class.getName:()Ljava/lang/String;
74: invokestatic  #214                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;Ljava/lang/Object;)V
77: aload_0
78: aload_1
79: invokestatic  #200                // Method org/bukkit/craftbukkit/util/CraftMagicNumbers.getBlock:(Lorg/bukkit/material/MaterialData;)Lnet/minecraft/world/level/block/state/BlockState;
82: putfield      #73                 // Field data:Lnet/minecraft/world/level/block/state/BlockState;
85: return
```

## setRawData(B)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBlockState`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBlockState.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_0
2: invokevirtual #230                // Method getType:()Lorg/bukkit/Material;
5: iload_1
6: invokestatic  #324                // Method org/bukkit/craftbukkit/util/CraftMagicNumbers.getBlock:(Lorg/bukkit/Material;B)Lnet/minecraft/world/level/block/state/BlockState;
9: putfield      #73                 // Field data:Lnet/minecraft/world/level/block/state/BlockState;
12: return
```

