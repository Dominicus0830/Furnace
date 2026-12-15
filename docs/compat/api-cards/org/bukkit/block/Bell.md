# org.bukkit.block.Bell

빠진 추상 멤버 8개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getResonatingTicks()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBell`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBell.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #124                // Method isResonating:()Z
4: ifeq          20
7: aload_0
8: invokevirtual #105                // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
11: checkcast     #107                // class net/minecraft/world/level/block/entity/BellBlockEntity
14: getfield      #117                // Field net/minecraft/world/level/block/entity/BellBlockEntity.ticks:I
17: goto          21
20: iconst_0
21: ireturn
```

## getShakingTicks()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBell`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBell.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #105                // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #107                // class net/minecraft/world/level/block/entity/BellBlockEntity
7: getfield      #117                // Field net/minecraft/world/level/block/entity/BellBlockEntity.ticks:I
10: ireturn
```

## isResonating()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBell`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBell.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #105                // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #107                // class net/minecraft/world/level/block/entity/BellBlockEntity
7: getfield      #121                // Field net/minecraft/world/level/block/entity/BellBlockEntity.resonating:Z
10: ireturn
```

## isShaking()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBell`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBell.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #105                // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #107                // class net/minecraft/world/level/block/entity/BellBlockEntity
7: getfield      #111                // Field net/minecraft/world/level/block/entity/BellBlockEntity.shaking:Z
10: ireturn
```

## ring()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBell`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBell.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aconst_null
2: aconst_null
3: invokevirtual #100                // Method ring:(Lorg/bukkit/entity/Entity;Lorg/bukkit/block/BlockFace;)Z
6: ireturn
```

## ring(Lorg/bukkit/block/BlockFace;)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBell`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBell.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aconst_null
2: aload_1
3: invokevirtual #100                // Method ring:(Lorg/bukkit/entity/Entity;Lorg/bukkit/block/BlockFace;)Z
6: ireturn
```

## ring(Lorg/bukkit/entity/Entity;)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBell`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBell.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: aconst_null
3: invokevirtual #100                // Method ring:(Lorg/bukkit/entity/Entity;Lorg/bukkit/block/BlockFace;)Z
6: ireturn
```

## ring(Lorg/bukkit/entity/Entity;Lorg/bukkit/block/BlockFace;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBell`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBell.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/BellBlock.attemptToRing(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z` — 없음

```
0: aload_2
1: ifnull        11
4: aload_2
5: invokevirtual #34                 // Method org/bukkit/block/BlockFace.isCartesian:()Z
8: ifeq          15
11: iconst_1
12: goto          16
15: iconst_0
16: ldc           #36                 // String direction must be cartesian, given %s
18: aload_2
19: invokestatic  #42                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;)V
22: aload_0
23: invokevirtual #46                 // Method getTileEntityFromWorld:()Lnet/minecraft/world/level/block/entity/BlockEntity;
26: astore_3
27: aload_3
28: ifnonnull     33
31: iconst_0
32: ireturn
33: aload_1
34: ifnull        47
37: aload_1
38: checkcast     #50                 // class org/bukkit/craftbukkit/entity/CraftEntity
41: invokevirtual #54                 // Method org/bukkit/craftbukkit/entity/CraftEntity.getHandle:()Lnet/minecraft/world/entity/Entity;
44: goto          48
47: aconst_null
48: astore        4
50: aload_2
51: invokestatic  #62                 // Method org/bukkit/craftbukkit/block/CraftBlock.blockFaceToNotch:(Lorg/bukkit/block/BlockFace;)Lnet/minecraft/core/Direction;
54: astore        5
56: getstatic     #68                 // Field net/minecraft/world/level/block/Blocks.BELL:Lnet/minecraft/world/level/block/Block;
59: checkcast     #70                 // class net/minecraft/world/level/block/BellBlock
62: aload         4
64: aload_0
65: getfield      #75                 // Field org/bukkit/craftbukkit/block/CraftBlockState.world:Lorg/bukkit/craftbukkit/CraftWorld;
68: invokevirtual #80                 // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
71: aload_0
72: invokevirtual #84                 // Method getPosition:()Lnet/minecraft/core/BlockPos;
75: aload         5
77: invokevirtual #88                 // Method net/minecraft/world/level/block/BellBlock.attemptToRing:(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z
80: ireturn
```

