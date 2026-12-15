# io.papermc.paper.block.MovingPiston

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getDirection()Lorg/bukkit/block/BlockFace;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftMovingPiston`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftMovingPiston.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/piston/PistonMovingBlockEntity.getDirection()Lnet/minecraft/core/Direction;` — 없음

```
0: aload_0
1: invokevirtual #37                 // Method getTileEntity:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #39                 // class net/minecraft/world/level/block/piston/PistonMovingBlockEntity
7: invokevirtual #54                 // Method net/minecraft/world/level/block/piston/PistonMovingBlockEntity.getDirection:()Lnet/minecraft/core/Direction;
10: invokestatic  #60                 // Method org/bukkit/craftbukkit/block/CraftBlock.notchToBlockFace:(Lnet/minecraft/core/Direction;)Lorg/bukkit/block/BlockFace;
13: areturn
```

## getMovingBlock()Lorg/bukkit/block/data/BlockData;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftMovingPiston`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftMovingPiston.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/piston/PistonMovingBlockEntity.getMovedState()Lnet/minecraft/world/level/block/state/BlockState;` — 없음

```
0: aload_0
1: invokevirtual #37                 // Method getTileEntity:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #39                 // class net/minecraft/world/level/block/piston/PistonMovingBlockEntity
7: invokevirtual #43                 // Method net/minecraft/world/level/block/piston/PistonMovingBlockEntity.getMovedState:()Lnet/minecraft/world/level/block/state/BlockState;
10: invokestatic  #49                 // Method org/bukkit/craftbukkit/block/data/CraftBlockData.fromData:(Lnet/minecraft/world/level/block/state/BlockState;)Lorg/bukkit/craftbukkit/block/data/CraftBlockData;
13: areturn
```

## isExtending()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftMovingPiston`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftMovingPiston.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/piston/PistonMovingBlockEntity.isExtending()Z` — 없음

```
0: aload_0
1: invokevirtual #37                 // Method getTileEntity:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #39                 // class net/minecraft/world/level/block/piston/PistonMovingBlockEntity
7: invokevirtual #64                 // Method net/minecraft/world/level/block/piston/PistonMovingBlockEntity.isExtending:()Z
10: ireturn
```

## isPistonHead()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftMovingPiston`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftMovingPiston.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/piston/PistonMovingBlockEntity.isSourcePiston()Z` — 없음

```
0: aload_0
1: invokevirtual #37                 // Method getTileEntity:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #39                 // class net/minecraft/world/level/block/piston/PistonMovingBlockEntity
7: invokevirtual #68                 // Method net/minecraft/world/level/block/piston/PistonMovingBlockEntity.isSourcePiston:()Z
10: ireturn
```

