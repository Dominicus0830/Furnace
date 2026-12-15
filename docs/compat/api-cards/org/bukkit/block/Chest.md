# org.bukkit.block.Chest

빠진 추상 멤버 1개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## isBlocked()Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftChest`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftChest.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/ChestBlock.isChestBlockedAt(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;)Z` — 없음
  - `net/minecraft/world/level/block/ChestBlock.getBlockType(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/block/DoubleBlockCombiner$BlockType;` — 없음
  - `net/minecraft/world/level/block/ChestBlock.getConnectedDirection(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/core/Direction;` — 없음
  - `net/minecraft/core/BlockPos.relative(Lnet/minecraft/core/Direction;)Lnet/minecraft/core/BlockPos;` — 구현
  - `net/minecraft/world/level/LevelAccessor.getBlockStateIfLoaded(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;` — 없음
  - `net/minecraft/world/level/block/state/BlockState.getBlock()Lnet/minecraft/world/level/block/Block;` — 없음
  - `net/minecraft/world/level/block/state/BlockState.is(Lnet/minecraft/world/level/block/Block;)Z` — 없음
  - `net/minecraft/core/Direction.getOpposite()Lnet/minecraft/core/Direction;` — 구현

```
0: aload_0
1: invokevirtual #54                 // Method isPlaced:()Z
4: ifne          9
7: iconst_0
8: ireturn
9: aload_0
10: invokevirtual #144                // Method getWorldHandle:()Lnet/minecraft/world/level/LevelAccessor;
13: astore_1
14: aload_1
15: aload_0
16: invokevirtual #105                // Method getPosition:()Lnet/minecraft/core/BlockPos;
19: invokestatic  #180                // Method net/minecraft/world/level/block/ChestBlock.isChestBlockedAt:(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;)Z
22: ifeq          27
25: iconst_1
26: ireturn
27: aload_0
28: getfield      #97                 // Field org/bukkit/craftbukkit/block/CraftBlockState.data:Lnet/minecraft/world/level/block/state/BlockState;
31: invokestatic  #186                // Method net/minecraft/world/level/block/ChestBlock.getBlockType:(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/block/DoubleBlockCombiner$BlockType;
34: getstatic     #190                // Field net/minecraft/world/level/block/DoubleBlockCombiner$BlockType.SINGLE:Lnet/minecraft/world/level/block/DoubleBlockCombiner$BlockType;
37: if_acmpne     42
40: iconst_0
41: ireturn
42: aload_0
43: getfield      #97                 // Field org/bukkit/craftbukkit/block/CraftBlockState.data:Lnet/minecraft/world/level/block/state/BlockState;
46: invokestatic  #194                // Method net/minecraft/world/level/block/ChestBlock.getConnectedDirection:(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/core/Direction;
49: astore_2
50: aload_0
51: invokevirtual #105                // Method getPosition:()Lnet/minecraft/core/BlockPos;
54: aload_2
55: invokevirtual #200                // Method net/minecraft/core/BlockPos.relative:(Lnet/minecraft/core/Direction;)Lnet/minecraft/core/BlockPos;
58: astore_3
59: aload_1
60: aload_3
61: invokeinterface #204,  2          // InterfaceMethod net/minecraft/world/level/LevelAccessor.getBlockStateIfLoaded:(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;
66: astore        4
68: aload         4
70: ifnull        123
73: aload         4
75: aload_0
76: getfield      #97                 // Field org/bukkit/craftbukkit/block/CraftBlockState.data:Lnet/minecraft/world/level/block/state/BlockState;
79: invokevirtual #210                // Method net/minecraft/world/level/block/state/BlockState.getBlock:()Lnet/minecraft/world/level/block/Block;
82: invokevirtual #214                // Method net/minecraft/world/level/block/state/BlockState.is:(Lnet/minecraft/world/level/block/Block;)Z
85: ifeq          123
88: aload         4
90: invokestatic  #186                // Method net/minecraft/world/level/block/ChestBlock.getBlockType:(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/block/DoubleBlockCombiner$BlockType;
93: getstatic     #190                // Field net/minecraft/world/level/block/DoubleBlockCombiner$BlockType.SINGLE:Lnet/minecraft/world/level/block/DoubleBlockCombiner$BlockType;
96: if_acmpeq     123
99: aload         4
101: invokestatic  #194                // Method net/minecraft/world/level/block/ChestBlock.getConnectedDirection:(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/core/Direction;
104: aload_2
105: invokevirtual #220                // Method net/minecraft/core/Direction.getOpposite:()Lnet/minecraft/core/Direction;
108: if_acmpne     123
111: aload_1
112: aload_3
113: invokestatic  #180                // Method net/minecraft/world/level/block/ChestBlock.isChestBlockedAt:(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;)Z
116: ifeq          123
119: iconst_1
120: goto          124
123: iconst_0
124: ireturn
```

