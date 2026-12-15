# org.bukkit.block.SculkCatalyst

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## bloom(Lio/papermc/paper/math/Position;I)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftSculkCatalyst`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftSculkCatalyst.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/SculkCatalystBlockEntity.getListener()Lnet/minecraft/world/level/block/entity/SculkCatalystBlockEntity$CatalystListener;` — 없음
  - `net/minecraft/world/level/block/entity/SculkCatalystBlockEntity.getBlockPos()Lnet/minecraft/core/BlockPos;` — 없음
  - `net/minecraft/world/level/block/entity/SculkCatalystBlockEntity.getBlockState()Lnet/minecraft/world/level/block/state/BlockState;` — 없음
  - `net/minecraft/server/level/ServerLevel.getRandom()Lnet/minecraft/util/RandomSource;` — 없음
  - `net/minecraft/world/level/block/entity/SculkCatalystBlockEntity$CatalystListener.bloom(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/util/RandomSource;)V` — 클래스 없음
  - `net/minecraft/world/level/block/entity/SculkCatalystBlockEntity$CatalystListener.getSculkSpreader()Lnet/minecraft/world/level/block/SculkSpreader;` — 클래스 없음
  - `net/minecraft/world/level/block/SculkSpreader.addCursors(Lnet/minecraft/core/BlockPos;I)V` — 클래스 없음

```
0: aload_1
1: invokestatic  #124                // Method com/google/common/base/Preconditions.checkNotNull:(Ljava/lang/Object;)Ljava/lang/Object;
4: pop
5: aload_0
6: invokevirtual #47                 // Method requirePlaced:()V
9: aload_0
10: invokevirtual #51                 // Method getTileEntity:()Lnet/minecraft/world/level/block/entity/BlockEntity;
13: checkcast     #12                 // class net/minecraft/world/level/block/entity/SculkCatalystBlockEntity
16: invokevirtual #55                 // Method net/minecraft/world/level/block/entity/SculkCatalystBlockEntity.getListener:()Lnet/minecraft/world/level/block/entity/SculkCatalystBlockEntity$CatalystListener;
19: aload_0
20: getfield      #60                 // Field org/bukkit/craftbukkit/block/CraftBlockState.world:Lorg/bukkit/craftbukkit/CraftWorld;
23: invokevirtual #66                 // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
26: aload_0
27: invokevirtual #51                 // Method getTileEntity:()Lnet/minecraft/world/level/block/entity/BlockEntity;
30: checkcast     #12                 // class net/minecraft/world/level/block/entity/SculkCatalystBlockEntity
33: invokevirtual #127                // Method net/minecraft/world/level/block/entity/SculkCatalystBlockEntity.getBlockPos:()Lnet/minecraft/core/BlockPos;
36: aload_0
37: invokevirtual #51                 // Method getTileEntity:()Lnet/minecraft/world/level/block/entity/BlockEntity;
40: checkcast     #12                 // class net/minecraft/world/level/block/entity/SculkCatalystBlockEntity
43: invokevirtual #130                // Method net/minecraft/world/level/block/entity/SculkCatalystBlockEntity.getBlockState:()Lnet/minecraft/world/level/block/state/BlockState;
46: aload_0
47: getfield      #60                 // Field org/bukkit/craftbukkit/block/CraftBlockState.world:Lorg/bukkit/craftbukkit/CraftWorld;
50: invokevirtual #66                 // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
53: invokevirtual #79                 // Method net/minecraft/server/level/ServerLevel.getRandom:()Lnet/minecraft/util/RandomSource;
56: invokevirtual #82                 // Method net/minecraft/world/level/block/entity/SculkCatalystBlockEntity$CatalystListener.bloom:(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/util/RandomSource;)V
59: aload_0
60: invokevirtual #51                 // Method getTileEntity:()Lnet/minecraft/world/level/block/entity/BlockEntity;
63: checkcast     #12                 // class net/minecraft/world/level/block/entity/SculkCatalystBlockEntity
66: invokevirtual #55                 // Method net/minecraft/world/level/block/entity/SculkCatalystBlockEntity.getListener:()Lnet/minecraft/world/level/block/entity/SculkCatalystBlockEntity$CatalystListener;
69: invokevirtual #86                 // Method net/minecraft/world/level/block/entity/SculkCatalystBlockEntity$CatalystListener.getSculkSpreader:()Lnet/minecraft/world/level/block/SculkSpreader;
72: aload_1
73: invokestatic  #136                // Method io/papermc/paper/util/MCUtil.toBlockPos:(Lio/papermc/paper/math/Position;)Lnet/minecraft/core/BlockPos;
76: iload_2
77: invokevirtual #109                // Method net/minecraft/world/level/block/SculkSpreader.addCursors:(Lnet/minecraft/core/BlockPos;I)V
80: return
```

## bloom(Lorg/bukkit/block/Block;I)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftSculkCatalyst`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftSculkCatalyst.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/SculkCatalystBlockEntity.getListener()Lnet/minecraft/world/level/block/entity/SculkCatalystBlockEntity$CatalystListener;` — 없음
  - `net/minecraft/server/level/ServerLevel.getRandom()Lnet/minecraft/util/RandomSource;` — 없음
  - `net/minecraft/world/level/block/entity/SculkCatalystBlockEntity$CatalystListener.bloom(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/util/RandomSource;)V` — 클래스 없음
  - `net/minecraft/world/level/block/entity/SculkCatalystBlockEntity$CatalystListener.getSculkSpreader()Lnet/minecraft/world/level/block/SculkSpreader;` — 클래스 없음
  - `net/minecraft/core/BlockPos.<init>(III)V` — 구현
  - `net/minecraft/world/level/block/SculkSpreader.addCursors(Lnet/minecraft/core/BlockPos;I)V` — 클래스 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #35                 // String block cannot be null
11: invokestatic  #41                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: iload_2
15: ifle          22
18: iconst_1
19: goto          23
22: iconst_0
23: ldc           #43                 // String charge must be positive
25: invokestatic  #41                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
28: aload_0
29: invokevirtual #47                 // Method requirePlaced:()V
32: aload_0
33: invokevirtual #51                 // Method getTileEntity:()Lnet/minecraft/world/level/block/entity/BlockEntity;
36: checkcast     #12                 // class net/minecraft/world/level/block/entity/SculkCatalystBlockEntity
39: invokevirtual #55                 // Method net/minecraft/world/level/block/entity/SculkCatalystBlockEntity.getListener:()Lnet/minecraft/world/level/block/entity/SculkCatalystBlockEntity$CatalystListener;
42: aload_0
43: getfield      #60                 // Field org/bukkit/craftbukkit/block/CraftBlockState.world:Lorg/bukkit/craftbukkit/CraftWorld;
46: invokevirtual #66                 // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
49: aload_0
50: invokevirtual #70                 // Method getPosition:()Lnet/minecraft/core/BlockPos;
53: aload_0
54: invokevirtual #73                 // Method getHandle:()Lnet/minecraft/world/level/block/state/BlockState;
57: aload_0
58: getfield      #60                 // Field org/bukkit/craftbukkit/block/CraftBlockState.world:Lorg/bukkit/craftbukkit/CraftWorld;
61: invokevirtual #66                 // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
64: invokevirtual #79                 // Method net/minecraft/server/level/ServerLevel.getRandom:()Lnet/minecraft/util/RandomSource;
67: invokevirtual #82                 // Method net/minecraft/world/level/block/entity/SculkCatalystBlockEntity$CatalystListener.bloom:(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/util/RandomSource;)V
70: aload_0
71: invokevirtual #51                 // Method getTileEntity:()Lnet/minecraft/world/level/block/entity/BlockEntity;
74: checkcast     #12                 // class net/minecraft/world/level/block/entity/SculkCatalystBlockEntity
77: invokevirtual #55                 // Method net/minecraft/world/level/block/entity/SculkCatalystBlockEntity.getListener:()Lnet/minecraft/world/level/block/entity/SculkCatalystBlockEntity$CatalystListener;
80: invokevirtual #86                 // Method net/minecraft/world/level/block/entity/SculkCatalystBlockEntity$CatalystListener.getSculkSpreader:()Lnet/minecraft/world/level/block/SculkSpreader;
83: new           #88                 // class net/minecraft/core/BlockPos
86: dup
87: aload_1
88: invokeinterface #94,  1           // InterfaceMethod org/bukkit/block/Block.getX:()I
93: aload_1
94: invokeinterface #97,  1           // InterfaceMethod org/bukkit/block/Block.getY:()I
99: aload_1
100: invokeinterface #100,  1          // InterfaceMethod org/bukkit/block/Block.getZ:()I
105: invokespecial #103                // Method net/minecraft/core/BlockPos."<init>":(III)V
108: iload_2
109: invokevirtual #109                // Method net/minecraft/world/level/block/SculkSpreader.addCursors:(Lnet/minecraft/core/BlockPos;I)V
112: return
```

