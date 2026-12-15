# org.bukkit.block.data.BlockData

빠진 추상 멤버 18개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## copyTo(Lorg/bukkit/block/data/BlockData;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.data.CraftBlockData`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/data/CraftBlockData.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/state/BlockState.getBlock()Lnet/minecraft/world/level/block/Block;` — 없음
  - `net/minecraft/world/level/block/Block.getStateDefinition()Lnet/minecraft/world/level/block/state/StateDefinition;` — 구현
  - `net/minecraft/world/level/block/state/StateDefinition.getProperties()Ljava/util/Collection;` — 구현
  - `net/minecraft/world/level/block/state/BlockState.hasProperty(Lnet/minecraft/world/level/block/state/properties/Property;)Z` — 없음

```
0: aload_1
1: checkcast     #2                  // class org/bukkit/craftbukkit/block/data/CraftBlockData
4: astore_2
5: aload_2
6: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
9: astore_3
10: aload_0
11: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
14: invokevirtual #174                // Method net/minecraft/world/level/block/state/BlockState.getBlock:()Lnet/minecraft/world/level/block/Block;
17: invokevirtual #446                // Method net/minecraft/world/level/block/Block.getStateDefinition:()Lnet/minecraft/world/level/block/state/StateDefinition;
20: invokevirtual #817                // Method net/minecraft/world/level/block/state/StateDefinition.getProperties:()Ljava/util/Collection;
23: invokeinterface #118,  1          // InterfaceMethod java/util/Collection.iterator:()Ljava/util/Iterator;
28: astore        4
30: aload         4
32: invokeinterface #124,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
37: ifeq          76
40: aload         4
42: invokeinterface #128,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
47: checkcast     #192                // class net/minecraft/world/level/block/state/properties/Property
50: astore        5
52: aload_3
53: aload         5
55: invokevirtual #821                // Method net/minecraft/world/level/block/state/BlockState.hasProperty:(Lnet/minecraft/world/level/block/state/properties/Property;)Z
58: ifeq          73
61: aload_0
62: aload_0
63: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
66: aload_3
67: aload         5
69: invokevirtual #825                // Method copyProperty:(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/properties/Property;)Lnet/minecraft/world/level/block/state/BlockState;
72: astore_3
73: goto          30
76: aload_2
77: aload_3
78: putfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
81: return
```

## getCollisionShape(Lorg/bukkit/Location;)Lorg/bukkit/util/VoxelShape;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.data.CraftBlockData`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/data/CraftBlockData.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/state/BlockState.getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/shapes/VoxelShape;` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #694                // String location must not be null
12: invokestatic  #170                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: invokevirtual #700                // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
19: checkcast     #677                // class org/bukkit/craftbukkit/CraftWorld
22: astore_2
23: aload_2
24: ifnull        31
27: iconst_1
28: goto          32
31: iconst_0
32: ldc_w         #702                // String location must not have a null world
35: invokestatic  #170                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
38: aload_1
39: invokestatic  #708                // Method org/bukkit/craftbukkit/util/CraftLocation.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
42: astore_3
43: aload_0
44: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
47: aload_2
48: invokevirtual #680                // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
51: aload_3
52: invokevirtual #748                // Method net/minecraft/world/level/block/state/BlockState.getCollisionShape:(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/shapes/VoxelShape;
55: astore        4
57: new           #750                // class org/bukkit/craftbukkit/util/CraftVoxelShape
60: dup
61: aload         4
63: invokespecial #753                // Method org/bukkit/craftbukkit/util/CraftVoxelShape."<init>":(Lnet/minecraft/world/phys/shapes/VoxelShape;)V
66: areturn
```

## getDestroySpeed(Lorg/bukkit/inventory/ItemStack;Z)F

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.data.CraftBlockData`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/data/CraftBlockData.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/ItemStack.getDestroySpeed(Lnet/minecraft/world/level/block/state/BlockState;)F` — 없음
  - `net/minecraft/core/Holder.value()Ljava/lang/Object;` — 구현
  - `net/minecraft/world/entity/ai/attributes/Attribute.getDefaultValue()D` — 구현
  - `net/minecraft/world/item/enchantment/EnchantmentHelper.forEachModifier(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V` — 클래스 없음
  - `net/minecraft/world/entity/ai/attributes/Attribute.sanitizeValue(D)D` — 구현

```
0: aload_1
1: invokestatic  #844                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.unwrap:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
4: astore_3
5: aload_3
6: aload_0
7: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
10: invokevirtual #847                // Method net/minecraft/world/item/ItemStack.getDestroySpeed:(Lnet/minecraft/world/level/block/state/BlockState;)F
13: fstore        4
15: fload         4
17: fconst_1
18: fcmpl
19: ifle          135
22: iload_2
23: ifeq          135
26: getstatic     #853                // Field net/minecraft/world/entity/ai/attributes/Attributes.MINING_EFFICIENCY:Lnet/minecraft/core/Holder;
29: astore        5
31: aload         5
33: invokeinterface #858,  1          // InterfaceMethod net/minecraft/core/Holder.value:()Ljava/lang/Object;
38: checkcast     #860                // class net/minecraft/world/entity/ai/attributes/Attribute
41: invokevirtual #864                // Method net/minecraft/world/entity/ai/attributes/Attribute.getDefaultValue:()D
44: dstore        6
46: new           #866                // class org/apache/commons/lang3/mutable/MutableDouble
49: dup
50: dload         6
52: invokespecial #869                // Method org/apache/commons/lang3/mutable/MutableDouble."<init>":(D)V
55: astore        8
57: new           #866                // class org/apache/commons/lang3/mutable/MutableDouble
60: dup
61: dconst_1
62: invokespecial #869                // Method org/apache/commons/lang3/mutable/MutableDouble."<init>":(D)V
65: astore        9
67: new           #866                // class org/apache/commons/lang3/mutable/MutableDouble
70: dup
71: dconst_1
72: invokespecial #869                // Method org/apache/commons/lang3/mutable/MutableDouble."<init>":(D)V
75: astore        10
77: aload_3
78: getstatic     #875                // Field net/minecraft/world/entity/EquipmentSlot.MAINHAND:Lnet/minecraft/world/entity/EquipmentSlot;
81: aload         8
83: aload         9
85: aload         10
87: invokedynamic #887,  0            // InvokeDynamic #8:accept:(Lorg/apache/commons/lang3/mutable/MutableDouble;Lorg/apache/commons/lang3/mutable/MutableDouble;Lorg/apache/commons/lang3/mutable/MutableDouble;)Ljava/util/function/BiConsumer;
92: invokestatic  #893                // Method net/minecraft/world/item/enchantment/EnchantmentHelper.forEachModifier:(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V
95: aload         8
97: invokevirtual #896                // Method org/apache/commons/lang3/mutable/MutableDouble.doubleValue:()D
100: aload         9
102: invokevirtual #896                // Method org/apache/commons/lang3/mutable/MutableDouble.doubleValue:()D
105: dmul
106: aload         10
108: invokevirtual #896                // Method org/apache/commons/lang3/mutable/MutableDouble.doubleValue:()D
111: dmul
112: dstore        11
114: fload         4
116: aload         5
118: invokeinterface #858,  1          // InterfaceMethod net/minecraft/core/Holder.value:()Ljava/lang/Object;
123: checkcast     #860                // class net/minecraft/world/entity/ai/attributes/Attribute
126: dload         11
128: invokevirtual #900                // Method net/minecraft/world/entity/ai/attributes/Attribute.sanitizeValue:(D)D
131: d2f
132: fadd
133: fstore        4
135: fload         4
137: freturn
```

## getLightEmission()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.data.CraftBlockData`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/data/CraftBlockData.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/state/BlockState.getLightEmission()I` — 없음

```
0: aload_0
1: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
4: invokevirtual #621                // Method net/minecraft/world/level/block/state/BlockState.getLightEmission:()I
7: ireturn
```

## getMapColor()Lorg/bukkit/Color;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.data.CraftBlockData`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/data/CraftBlockData.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/state/BlockState.getMapColor(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/MapColor;` — 없음

```
0: aload_0
1: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
4: aconst_null
5: aconst_null
6: invokevirtual #760                // Method net/minecraft/world/level/block/state/BlockState.getMapColor:(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/MapColor;
9: getfield      #765                // Field net/minecraft/world/level/material/MapColor.col:I
12: invokestatic  #771                // Method org/bukkit/Color.fromRGB:(I)Lorg/bukkit/Color;
15: areturn
```

## getPistonMoveReaction()Lorg/bukkit/block/PistonMoveReaction;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.data.CraftBlockData`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/data/CraftBlockData.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/state/BlockState.getPistonPushReaction()Lnet/minecraft/world/level/material/PushReaction;` — 없음
  - `net/minecraft/world/level/material/PushReaction.ordinal()I` — 없음

```
0: aload_0
1: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
4: invokevirtual #658                // Method net/minecraft/world/level/block/state/BlockState.getPistonPushReaction:()Lnet/minecraft/world/level/material/PushReaction;
7: invokevirtual #661                // Method net/minecraft/world/level/material/PushReaction.ordinal:()I
10: invokestatic  #667                // Method org/bukkit/block/PistonMoveReaction.getById:(I)Lorg/bukkit/block/PistonMoveReaction;
13: areturn
```

## getPlacementMaterial()Lorg/bukkit/Material;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.data.CraftBlockData`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/data/CraftBlockData.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/state/BlockState.getBlock()Lnet/minecraft/world/level/block/Block;` — 없음
  - `net/minecraft/world/level/block/Block.asItem()Lnet/minecraft/world/item/Item;` — 구현

```
0: aload_0
1: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
4: invokevirtual #174                // Method net/minecraft/world/level/block/state/BlockState.getBlock:()Lnet/minecraft/world/level/block/Block;
7: invokevirtual #776                // Method net/minecraft/world/level/block/Block.asItem:()Lnet/minecraft/world/item/Item;
10: invokestatic  #782                // Method org/bukkit/craftbukkit/inventory/CraftItemType.minecraftToBukkit:(Lnet/minecraft/world/item/Item;)Lorg/bukkit/Material;
13: areturn
```

## getSoundGroup()Lorg/bukkit/SoundGroup;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.data.CraftBlockData`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/data/CraftBlockData.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/state/BlockState.getSoundType()Lnet/minecraft/world/level/block/SoundType;` — 없음

```
0: aload_0
1: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
4: invokevirtual #613                // Method net/minecraft/world/level/block/state/BlockState.getSoundType:()Lnet/minecraft/world/level/block/SoundType;
7: invokestatic  #618                // Method org/bukkit/craftbukkit/CraftSoundGroup.getSoundGroup:(Lnet/minecraft/world/level/block/SoundType;)Lorg/bukkit/SoundGroup;
10: areturn
```

## isFaceSturdy(Lorg/bukkit/block/BlockFace;Lorg/bukkit/block/BlockSupport;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.data.CraftBlockData`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/data/CraftBlockData.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/state/BlockState.isFaceSturdy(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/world/level/block/SupportType;)Z` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #718                // String face must not be null
12: invokestatic  #170                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_2
16: ifnull        23
19: iconst_1
20: goto          24
23: iconst_0
24: ldc_w         #720                // String support must not be null
27: invokestatic  #170                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
30: aload_0
31: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
34: getstatic     #726                // Field net/minecraft/world/level/EmptyBlockGetter.INSTANCE:Lnet/minecraft/world/level/EmptyBlockGetter;
37: getstatic     #731                // Field net/minecraft/core/BlockPos.ZERO:Lnet/minecraft/core/BlockPos;
40: aload_1
41: invokestatic  #258                // Method org/bukkit/craftbukkit/block/CraftBlock.blockFaceToNotch:(Lorg/bukkit/block/BlockFace;)Lnet/minecraft/core/Direction;
44: aload_2
45: invokestatic  #736                // Method org/bukkit/craftbukkit/block/CraftBlockSupport.toNMS:(Lorg/bukkit/block/BlockSupport;)Lnet/minecraft/world/level/block/SupportType;
48: invokevirtual #739                // Method net/minecraft/world/level/block/state/BlockState.isFaceSturdy:(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/world/level/block/SupportType;)Z
51: ireturn
```

## isOccluding()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.data.CraftBlockData`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/data/CraftBlockData.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/state/BlockState.canOcclude()Z` — 없음

```
0: aload_0
1: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
4: invokevirtual #625                // Method net/minecraft/world/level/block/state/BlockState.canOcclude:()Z
7: ireturn
```

## isPreferredTool(Lorg/bukkit/inventory/ItemStack;)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.data.CraftBlockData`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/data/CraftBlockData.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #632                // String tool must not be null
12: invokestatic  #170                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: invokestatic  #638                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
19: astore_2
20: aload_0
21: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
24: aload_2
25: invokestatic  #641                // Method isPreferredTool:(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/item/ItemStack;)Z
28: ireturn
```

## isRandomlyTicked()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.data.CraftBlockData`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/data/CraftBlockData.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/state/BlockState.isRandomlyTicking()Z` — 없음

```
0: aload_0
1: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
4: invokevirtual #918                // Method net/minecraft/world/level/block/state/BlockState.isRandomlyTicking:()Z
7: ireturn
```

## isSupported(Lorg/bukkit/Location;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.data.CraftBlockData`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/data/CraftBlockData.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/state/BlockState.canSurvive(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #694                // String location must not be null
12: invokestatic  #170                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: invokevirtual #700                // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
19: checkcast     #677                // class org/bukkit/craftbukkit/CraftWorld
22: astore_2
23: aload_2
24: ifnull        31
27: iconst_1
28: goto          32
31: iconst_0
32: ldc_w         #702                // String location must not have a null world
35: invokestatic  #170                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
38: aload_1
39: invokestatic  #708                // Method org/bukkit/craftbukkit/util/CraftLocation.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
42: astore_3
43: aload_0
44: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
47: aload_2
48: invokevirtual #680                // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
51: aload_3
52: invokevirtual #688                // Method net/minecraft/world/level/block/state/BlockState.canSurvive:(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z
55: ireturn
```

## isSupported(Lorg/bukkit/block/Block;)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.data.CraftBlockData`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/data/CraftBlockData.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/state/BlockState.canSurvive(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #671                // String block must not be null
12: invokestatic  #170                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: checkcast     #213                // class org/bukkit/craftbukkit/block/CraftBlock
19: astore_2
20: aload_0
21: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
24: aload_2
25: invokevirtual #675                // Method org/bukkit/craftbukkit/block/CraftBlock.getCraftWorld:()Lorg/bukkit/craftbukkit/CraftWorld;
28: invokevirtual #680                // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
31: aload_2
32: invokevirtual #684                // Method org/bukkit/craftbukkit/block/CraftBlock.getPosition:()Lnet/minecraft/core/BlockPos;
35: invokevirtual #688                // Method net/minecraft/world/level/block/state/BlockState.canSurvive:(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z
38: ireturn
```

## merge(Lorg/bukkit/block/data/BlockData;)Lorg/bukkit/block/data/BlockData;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.data.CraftBlockData`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/data/CraftBlockData.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/state/BlockState.getBlock()Lnet/minecraft/world/level/block/Block;` — 없음
  - `net/minecraft/world/level/block/state/BlockState.getValue(Lnet/minecraft/world/level/block/state/properties/Property;)Ljava/lang/Comparable;` — 없음
  - `net/minecraft/world/level/block/state/BlockState.setValue(Lnet/minecraft/world/level/block/state/properties/Property;Ljava/lang/Comparable;)Ljava/lang/Object;` — 없음

```
0: aload_1
1: checkcast     #2                  // class org/bukkit/craftbukkit/block/data/CraftBlockData
4: astore_2
5: aload_2
6: getfield      #147                // Field parsedStates:Ljava/util/Map;
9: ifnull        16
12: iconst_1
13: goto          17
16: iconst_0
17: ldc           #164                // String Data not created via string parsing
19: invokestatic  #170                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
22: aload_0
23: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
26: invokevirtual #174                // Method net/minecraft/world/level/block/state/BlockState.getBlock:()Lnet/minecraft/world/level/block/Block;
29: aload_2
30: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
33: invokevirtual #174                // Method net/minecraft/world/level/block/state/BlockState.getBlock:()Lnet/minecraft/world/level/block/Block;
36: if_acmpne     43
39: iconst_1
40: goto          44
43: iconst_0
44: ldc           #176                // String States have different types (got %s, expected %s)
46: aload_1
47: aload_0
48: invokestatic  #179                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;Ljava/lang/Object;)V
51: aload_0
52: invokevirtual #183                // Method clone:()Lorg/bukkit/block/data/BlockData;
55: checkcast     #2                  // class org/bukkit/craftbukkit/block/data/CraftBlockData
58: astore_3
59: aload_3
60: aconst_null
61: putfield      #147                // Field parsedStates:Ljava/util/Map;
64: aload_2
65: getfield      #147                // Field parsedStates:Ljava/util/Map;
68: invokeinterface #187,  1          // InterfaceMethod java/util/Map.keySet:()Ljava/util/Set;
73: invokeinterface #190,  1          // InterfaceMethod java/util/Set.iterator:()Ljava/util/Iterator;
78: astore        4
80: aload         4
82: invokeinterface #124,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
87: ifeq          130
90: aload         4
92: invokeinterface #128,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
97: checkcast     #192                // class net/minecraft/world/level/block/state/properties/Property
100: astore        5
102: aload_3
103: aload_3
104: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
107: aload         5
109: aload_2
110: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
113: aload         5
115: invokevirtual #87                 // Method net/minecraft/world/level/block/state/BlockState.getValue:(Lnet/minecraft/world/level/block/state/properties/Property;)Ljava/lang/Comparable;
118: invokevirtual #158                // Method net/minecraft/world/level/block/state/BlockState.setValue:(Lnet/minecraft/world/level/block/state/properties/Property;Ljava/lang/Comparable;)Ljava/lang/Object;
121: checkcast     #75                 // class net/minecraft/world/level/block/state/BlockState
124: putfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
127: goto          80
130: aload_3
131: areturn
```

## mirror(Lorg/bukkit/block/structure/Mirror;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.data.CraftBlockData`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/data/CraftBlockData.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/Mirror.valueOf(Ljava/lang/String;)Lnet/minecraft/world/level/block/Mirror;` — 구현
  - `net/minecraft/world/level/block/state/BlockState.mirror(Lnet/minecraft/world/level/block/Mirror;)Lnet/minecraft/world/level/block/state/BlockState;` — 없음

```
0: aload_0
1: aload_0
2: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
5: aload_1
6: invokevirtual #803                // Method org/bukkit/block/structure/Mirror.name:()Ljava/lang/String;
9: invokestatic  #808                // Method net/minecraft/world/level/block/Mirror.valueOf:(Ljava/lang/String;)Lnet/minecraft/world/level/block/Mirror;
12: invokevirtual #811                // Method net/minecraft/world/level/block/state/BlockState.mirror:(Lnet/minecraft/world/level/block/Mirror;)Lnet/minecraft/world/level/block/state/BlockState;
15: putfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
18: return
```

## requiresCorrectToolForDrops()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.data.CraftBlockData`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/data/CraftBlockData.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/state/BlockState.requiresCorrectToolForDrops()Z` — 없음

```
0: aload_0
1: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
4: invokevirtual #628                // Method net/minecraft/world/level/block/state/BlockState.requiresCorrectToolForDrops:()Z
7: ireturn
```

## rotate(Lorg/bukkit/block/structure/StructureRotation;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.data.CraftBlockData`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/data/CraftBlockData.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/Rotation.valueOf(Ljava/lang/String;)Lnet/minecraft/world/level/block/Rotation;` — 구현
  - `net/minecraft/world/level/block/state/BlockState.rotate(Lnet/minecraft/world/level/block/Rotation;)Lnet/minecraft/world/level/block/state/BlockState;` — 없음

```
0: aload_0
1: aload_0
2: getfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
5: aload_1
6: invokevirtual #788                // Method org/bukkit/block/structure/StructureRotation.name:()Ljava/lang/String;
9: invokestatic  #793                // Method net/minecraft/world/level/block/Rotation.valueOf:(Ljava/lang/String;)Lnet/minecraft/world/level/block/Rotation;
12: invokevirtual #796                // Method net/minecraft/world/level/block/state/BlockState.rotate:(Lnet/minecraft/world/level/block/Rotation;)Lnet/minecraft/world/level/block/state/BlockState;
15: putfield      #71                 // Field state:Lnet/minecraft/world/level/block/state/BlockState;
18: return
```

