# org.bukkit.block.EnderChest

빠진 추상 멤버 1개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## isBlocked()Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftEnderChest`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftEnderChest.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/core/BlockPos.above()Lnet/minecraft/core/BlockPos;` — 구현
  - `net/minecraft/world/level/LevelAccessor.getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;` — 없음
  - `net/minecraft/world/level/block/state/BlockState.isRedstoneConductor(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Z` — 없음

```
0: aload_0
1: invokevirtual #65                 // Method getPosition:()Lnet/minecraft/core/BlockPos;
4: invokevirtual #94                 // Method net/minecraft/core/BlockPos.above:()Lnet/minecraft/core/BlockPos;
7: astore_1
8: aload_0
9: invokevirtual #97                 // Method isPlaced:()Z
12: ifeq          40
15: aload_0
16: invokevirtual #51                 // Method getWorldHandle:()Lnet/minecraft/world/level/LevelAccessor;
19: aload_1
20: invokeinterface #102,  2          // InterfaceMethod net/minecraft/world/level/LevelAccessor.getBlockState:(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;
25: aload_0
26: invokevirtual #51                 // Method getWorldHandle:()Lnet/minecraft/world/level/LevelAccessor;
29: aload_1
30: invokevirtual #108                // Method net/minecraft/world/level/block/state/BlockState.isRedstoneConductor:(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Z
33: ifeq          40
36: iconst_1
37: goto          41
40: iconst_0
41: ireturn
```

