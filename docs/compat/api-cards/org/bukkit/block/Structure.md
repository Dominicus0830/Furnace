# org.bukkit.block.Structure

빠진 추상 멤버 27개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getAuthor()Ljava/lang/String;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
7: getfield      #57                 // Field net/minecraft/world/level/block/entity/StructureBlockEntity.author:Ljava/lang/String;
10: areturn
```

## getIntegrity()F

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
7: getfield      #257                // Field net/minecraft/world/level/block/entity/StructureBlockEntity.integrity:F
10: freturn
```

## getMetadata()Ljava/lang/String;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
7: getfield      #278                // Field net/minecraft/world/level/block/entity/StructureBlockEntity.metaData:Ljava/lang/String;
10: areturn
```

## getMirror()Lorg/bukkit/block/structure/Mirror;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/Mirror.name()Ljava/lang/String;` — 없음

```
0: aload_0
1: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
7: getfield      #163                // Field net/minecraft/world/level/block/entity/StructureBlockEntity.mirror:Lnet/minecraft/world/level/block/Mirror;
10: invokevirtual #167                // Method net/minecraft/world/level/block/Mirror.name:()Ljava/lang/String;
13: invokestatic  #170                // Method org/bukkit/block/structure/Mirror.valueOf:(Ljava/lang/String;)Lorg/bukkit/block/structure/Mirror;
16: areturn
```

## getRelativePosition()Lorg/bukkit/util/BlockVector;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
7: getfield      #89                 // Field net/minecraft/world/level/block/entity/StructureBlockEntity.structurePos:Lnet/minecraft/core/BlockPos;
10: invokestatic  #95                 // Method org/bukkit/craftbukkit/util/CraftBlockVector.toBukkit:(Lnet/minecraft/core/Vec3i;)Lorg/bukkit/util/BlockVector;
13: areturn
```

## getRotation()Lorg/bukkit/block/structure/StructureRotation;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/Rotation.name()Ljava/lang/String;` — 없음

```
0: aload_0
1: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
7: getfield      #186                // Field net/minecraft/world/level/block/entity/StructureBlockEntity.rotation:Lnet/minecraft/world/level/block/Rotation;
10: invokevirtual #190                // Method net/minecraft/world/level/block/Rotation.name:()Ljava/lang/String;
13: invokestatic  #193                // Method org/bukkit/block/structure/StructureRotation.valueOf:(Ljava/lang/String;)Lorg/bukkit/block/structure/StructureRotation;
16: areturn
```

## getSeed()J

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
7: getfield      #265                // Field net/minecraft/world/level/block/entity/StructureBlockEntity.seed:J
10: lreturn
```

## getStructureName()Ljava/lang/String;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/StructureBlockEntity.getStructureName()Ljava/lang/String;` — 없음

```
0: aload_0
1: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
7: invokevirtual #39                 // Method net/minecraft/world/level/block/entity/StructureBlockEntity.getStructureName:()Ljava/lang/String;
10: areturn
```

## getStructureSize()Lorg/bukkit/util/BlockVector;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
7: getfield      #139                // Field net/minecraft/world/level/block/entity/StructureBlockEntity.structureSize:Lnet/minecraft/core/Vec3i;
10: invokestatic  #95                 // Method org/bukkit/craftbukkit/util/CraftBlockVector.toBukkit:(Lnet/minecraft/core/Vec3i;)Lorg/bukkit/util/BlockVector;
13: areturn
```

## getUsageMode()Lorg/bukkit/block/structure/UsageMode;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/StructureBlockEntity.getMode()Lnet/minecraft/world/level/block/state/properties/StructureMode;` — 없음
  - `net/minecraft/world/level/block/state/properties/StructureMode.name()Ljava/lang/String;` — 없음

```
0: aload_0
1: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
7: invokevirtual #216                // Method net/minecraft/world/level/block/entity/StructureBlockEntity.getMode:()Lnet/minecraft/world/level/block/state/properties/StructureMode;
10: invokevirtual #217                // Method net/minecraft/world/level/block/state/properties/StructureMode.name:()Ljava/lang/String;
13: invokestatic  #220                // Method org/bukkit/block/structure/UsageMode.valueOf:(Ljava/lang/String;)Lorg/bukkit/block/structure/UsageMode;
16: areturn
```

## isBoundingBoxVisible()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
7: getfield      #237                // Field net/minecraft/world/level/block/entity/StructureBlockEntity.showBoundingBox:Z
10: ireturn
```

## isIgnoreEntities()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
7: getfield      #226                // Field net/minecraft/world/level/block/entity/StructureBlockEntity.ignoreEntities:Z
10: ireturn
```

## isShowAir()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
7: getfield      #232                // Field net/minecraft/world/level/block/entity/StructureBlockEntity.showAir:Z
10: ireturn
```

## setAuthor(Ljava/lang/String;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #60                 // String Author name cannot be null
11: invokestatic  #49                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_1
15: invokevirtual #66                 // Method java/lang/String.isEmpty:()Z
18: ifne          25
21: iconst_1
22: goto          26
25: iconst_0
26: ldc           #68                 // String Author name cannot be empty
28: invokestatic  #49                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
31: aload_0
32: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
35: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
38: aload_1
39: putfield      #57                 // Field net/minecraft/world/level/block/entity/StructureBlockEntity.author:Ljava/lang/String;
42: return
```

## setAuthor(Lorg/bukkit/entity/LivingEntity;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/StructureBlockEntity.createdBy(Lnet/minecraft/world/entity/LivingEntity;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #71                 // String Structure Block author entity cannot be null
11: invokestatic  #49                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
18: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
21: aload_1
22: checkcast     #73                 // class org/bukkit/craftbukkit/entity/CraftLivingEntity
25: invokevirtual #77                 // Method org/bukkit/craftbukkit/entity/CraftLivingEntity.getHandle:()Lnet/minecraft/world/entity/LivingEntity;
28: invokevirtual #81                 // Method net/minecraft/world/level/block/entity/StructureBlockEntity.createdBy:(Lnet/minecraft/world/entity/LivingEntity;)V
31: return
```

## setBoundingBoxVisible(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
7: iload_1
8: putfield      #237                // Field net/minecraft/world/level/block/entity/StructureBlockEntity.showBoundingBox:Z
11: return
```

## setIgnoreEntities(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
7: iload_1
8: putfield      #226                // Field net/minecraft/world/level/block/entity/StructureBlockEntity.ignoreEntities:Z
11: return
```

## setIntegrity(F)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드: 없음

```
0: fload_1
1: fconst_0
2: fconst_1
3: invokestatic  #243                // Method isBetween:(FFF)Z
6: ldc           #245                // String Integrity must be between 0.0f and 1.0f but got %s
8: fload_1
9: invokestatic  #250                // Method java/lang/Float.valueOf:(F)Ljava/lang/Float;
12: invokestatic  #253                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;)V
15: aload_0
16: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
19: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
22: fload_1
23: putfield      #257                // Field net/minecraft/world/level/block/entity/StructureBlockEntity.integrity:F
26: return
```

## setMetadata(Ljava/lang/String;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #270                // String Structure metadata cannot be null
12: invokestatic  #49                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: invokevirtual #272                // Method getUsageMode:()Lorg/bukkit/block/structure/UsageMode;
19: getstatic     #275                // Field org/bukkit/block/structure/UsageMode.DATA:Lorg/bukkit/block/structure/UsageMode;
22: if_acmpne     36
25: aload_0
26: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
29: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
32: aload_1
33: putfield      #278                // Field net/minecraft/world/level/block/entity/StructureBlockEntity.metaData:Ljava/lang/String;
36: return
```

## setMirror(Lorg/bukkit/block/structure/Mirror;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/Mirror.valueOf(Ljava/lang/String;)Lnet/minecraft/world/level/block/Mirror;` — 구현

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #150                // String Mirror cannot be null
11: invokestatic  #49                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
18: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
21: aload_1
22: invokevirtual #154                // Method org/bukkit/block/structure/Mirror.name:()Ljava/lang/String;
25: invokestatic  #159                // Method net/minecraft/world/level/block/Mirror.valueOf:(Ljava/lang/String;)Lnet/minecraft/world/level/block/Mirror;
28: putfield      #163                // Field net/minecraft/world/level/block/entity/StructureBlockEntity.mirror:Lnet/minecraft/world/level/block/Mirror;
31: return
```

## setRelativePosition(Lorg/bukkit/util/BlockVector;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: invokevirtual #103                // Method org/bukkit/util/BlockVector.getBlockX:()I
4: bipush        -48
6: bipush        48
8: invokestatic  #107                // Method isBetween:(III)Z
11: ldc           #109                // String Structure Size (X) must be between -%s and %s but got %s
13: bipush        48
15: invokestatic  #115                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
18: bipush        48
20: invokestatic  #115                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
23: aload_1
24: invokevirtual #103                // Method org/bukkit/util/BlockVector.getBlockX:()I
27: invokestatic  #115                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
30: invokestatic  #118                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V
33: aload_1
34: invokevirtual #121                // Method org/bukkit/util/BlockVector.getBlockY:()I
37: bipush        -48
39: bipush        48
41: invokestatic  #107                // Method isBetween:(III)Z
44: ldc           #123                // String Structure Size (Y) must be between -%s and %s but got %s
46: bipush        48
48: invokestatic  #115                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
51: bipush        48
53: invokestatic  #115                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
56: aload_1
57: invokevirtual #121                // Method org/bukkit/util/BlockVector.getBlockY:()I
60: invokestatic  #115                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
63: invokestatic  #118                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V
66: aload_1
67: invokevirtual #126                // Method org/bukkit/util/BlockVector.getBlockZ:()I
70: bipush        -48
72: bipush        48
74: invokestatic  #107                // Method isBetween:(III)Z
77: ldc           #128                // String Structure Size (Z) must be between -%s and %s but got %s
79: bipush        48
81: invokestatic  #115                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
84: bipush        48
86: invokestatic  #115                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
89: aload_1
90: invokevirtual #126                // Method org/bukkit/util/BlockVector.getBlockZ:()I
93: invokestatic  #115                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
96: invokestatic  #118                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V
99: aload_0
100: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
103: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
106: aload_1
107: invokestatic  #132                // Method org/bukkit/craftbukkit/util/CraftBlockVector.toBlockPosition:(Lorg/bukkit/util/BlockVector;)Lnet/minecraft/core/BlockPos;
110: putfield      #89                 // Field net/minecraft/world/level/block/entity/StructureBlockEntity.structurePos:Lnet/minecraft/core/BlockPos;
113: return
```

## setRotation(Lorg/bukkit/block/structure/StructureRotation;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/Rotation.valueOf(Ljava/lang/String;)Lnet/minecraft/world/level/block/Rotation;` — 구현

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #174                // String StructureRotation cannot be null
11: invokestatic  #49                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
18: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
21: aload_1
22: invokevirtual #177                // Method org/bukkit/block/structure/StructureRotation.name:()Ljava/lang/String;
25: invokestatic  #182                // Method net/minecraft/world/level/block/Rotation.valueOf:(Ljava/lang/String;)Lnet/minecraft/world/level/block/Rotation;
28: putfield      #186                // Field net/minecraft/world/level/block/entity/StructureBlockEntity.rotation:Lnet/minecraft/world/level/block/Rotation;
31: return
```

## setSeed(J)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
7: lload_1
8: putfield      #265                // Field net/minecraft/world/level/block/entity/StructureBlockEntity.seed:J
11: return
```

## setShowAir(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
7: iload_1
8: putfield      #232                // Field net/minecraft/world/level/block/entity/StructureBlockEntity.showAir:Z
11: return
```

## setStructureName(Ljava/lang/String;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/StructureBlockEntity.setStructureName(Ljava/lang/String;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #43                 // String Structure name cannot be null
11: invokestatic  #49                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
18: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
21: aload_1
22: invokevirtual #51                 // Method net/minecraft/world/level/block/entity/StructureBlockEntity.setStructureName:(Ljava/lang/String;)V
25: return
```

## setStructureSize(Lorg/bukkit/util/BlockVector;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: invokevirtual #103                // Method org/bukkit/util/BlockVector.getBlockX:()I
4: iconst_0
5: bipush        48
7: invokestatic  #107                // Method isBetween:(III)Z
10: ldc           #142                // String Structure Size (X) must be between %s and %s but got %s
12: iconst_0
13: invokestatic  #115                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
16: bipush        48
18: invokestatic  #115                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
21: aload_1
22: invokevirtual #103                // Method org/bukkit/util/BlockVector.getBlockX:()I
25: invokestatic  #115                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
28: invokestatic  #118                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V
31: aload_1
32: invokevirtual #121                // Method org/bukkit/util/BlockVector.getBlockY:()I
35: iconst_0
36: bipush        48
38: invokestatic  #107                // Method isBetween:(III)Z
41: ldc           #144                // String Structure Size (Y) must be between %s and %s but got %s
43: iconst_0
44: invokestatic  #115                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
47: bipush        48
49: invokestatic  #115                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
52: aload_1
53: invokevirtual #121                // Method org/bukkit/util/BlockVector.getBlockY:()I
56: invokestatic  #115                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
59: invokestatic  #118                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V
62: aload_1
63: invokevirtual #126                // Method org/bukkit/util/BlockVector.getBlockZ:()I
66: iconst_0
67: bipush        48
69: invokestatic  #107                // Method isBetween:(III)Z
72: ldc           #146                // String Structure Size (Z) must be between %s and %s but got %s
74: iconst_0
75: invokestatic  #115                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
78: bipush        48
80: invokestatic  #115                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
83: aload_1
84: invokevirtual #126                // Method org/bukkit/util/BlockVector.getBlockZ:()I
87: invokestatic  #115                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
90: invokestatic  #118                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V
93: aload_0
94: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
97: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
100: aload_1
101: invokestatic  #132                // Method org/bukkit/craftbukkit/util/CraftBlockVector.toBlockPosition:(Lorg/bukkit/util/BlockVector;)Lnet/minecraft/core/BlockPos;
104: putfield      #139                // Field net/minecraft/world/level/block/entity/StructureBlockEntity.structureSize:Lnet/minecraft/core/Vec3i;
107: return
```

## setUsageMode(Lorg/bukkit/block/structure/UsageMode;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftStructureBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftStructureBlock.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/state/properties/StructureMode.valueOf(Ljava/lang/String;)Lnet/minecraft/world/level/block/state/properties/StructureMode;` — 구현

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #197                // String UsageMode cannot be null
11: invokestatic  #49                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #35                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
18: checkcast     #37                 // class net/minecraft/world/level/block/entity/StructureBlockEntity
21: aload_1
22: invokevirtual #200                // Method org/bukkit/block/structure/UsageMode.name:()Ljava/lang/String;
25: invokestatic  #205                // Method net/minecraft/world/level/block/state/properties/StructureMode.valueOf:(Ljava/lang/String;)Lnet/minecraft/world/level/block/state/properties/StructureMode;
28: putfield      #209                // Field net/minecraft/world/level/block/entity/StructureBlockEntity.mode:Lnet/minecraft/world/level/block/state/properties/StructureMode;
31: return
```

