# org.bukkit.block.Dropper

빠진 추상 멤버 1개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## drop()V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftDropper`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftDropper.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/DropperBlock.dispenseFrom(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)V` — 없음

```
0: aload_0
1: invokevirtual #54                 // Method ensureNoWorldGeneration:()V
4: aload_0
5: invokevirtual #58                 // Method getBlock:()Lorg/bukkit/craftbukkit/block/CraftBlock;
8: astore_1
9: aload_1
10: invokeinterface #64,  1           // InterfaceMethod org/bukkit/block/Block.getType:()Lorg/bukkit/Material;
15: getstatic     #70                 // Field org/bukkit/Material.DROPPER:Lorg/bukkit/Material;
18: if_acmpne     52
21: aload_0
22: invokevirtual #74                 // Method getWorld:()Lorg/bukkit/World;
25: checkcast     #76                 // class org/bukkit/craftbukkit/CraftWorld
28: astore_2
29: getstatic     #81                 // Field net/minecraft/world/level/block/Blocks.DROPPER:Lnet/minecraft/world/level/block/Block;
32: checkcast     #83                 // class net/minecraft/world/level/block/DropperBlock
35: astore_3
36: aload_3
37: aload_2
38: invokevirtual #87                 // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
41: aload_0
42: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/level/block/state/BlockState;
45: aload_0
46: invokevirtual #94                 // Method getPosition:()Lnet/minecraft/core/BlockPos;
49: invokevirtual #98                 // Method net/minecraft/world/level/block/DropperBlock.dispenseFrom:(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)V
52: return
```

