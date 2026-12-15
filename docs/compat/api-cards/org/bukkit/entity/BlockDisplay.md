# org.bukkit.entity.BlockDisplay

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getBlock()Lorg/bukkit/block/data/BlockData;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftBlockDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftBlockDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display$BlockDisplay.getBlockState()Lnet/minecraft/world/level/block/state/BlockState;` — 없음

```
0: aload_0
1: invokevirtual #36                 // Method getHandle:()Lnet/minecraft/world/entity/Display$BlockDisplay;
4: invokevirtual #40                 // Method net/minecraft/world/entity/Display$BlockDisplay.getBlockState:()Lnet/minecraft/world/level/block/state/BlockState;
7: invokestatic  #46                 // Method org/bukkit/craftbukkit/block/data/CraftBlockData.fromData:(Lnet/minecraft/world/level/block/state/BlockState;)Lorg/bukkit/craftbukkit/block/data/CraftBlockData;
10: areturn
```

## setBlock(Lorg/bukkit/block/data/BlockData;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftBlockDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftBlockDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display$BlockDisplay.setBlockState(Lnet/minecraft/world/level/block/state/BlockState;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #50                 // String Block cannot be null
11: invokestatic  #56                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #36                 // Method getHandle:()Lnet/minecraft/world/entity/Display$BlockDisplay;
18: aload_1
19: checkcast     #42                 // class org/bukkit/craftbukkit/block/data/CraftBlockData
22: invokevirtual #59                 // Method org/bukkit/craftbukkit/block/data/CraftBlockData.getState:()Lnet/minecraft/world/level/block/state/BlockState;
25: invokevirtual #63                 // Method net/minecraft/world/entity/Display$BlockDisplay.setBlockState:(Lnet/minecraft/world/level/block/state/BlockState;)V
28: return
```

