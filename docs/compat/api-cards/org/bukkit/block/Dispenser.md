# org.bukkit.block.Dispenser

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## dispense()Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftDispenser`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftDispenser.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/DispenserBlock.dispenseFrom(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)V` — 없음

```
0: aload_0
1: invokevirtual #84                 // Method ensureNoWorldGeneration:()V
4: aload_0
5: invokevirtual #55                 // Method getBlock:()Lorg/bukkit/craftbukkit/block/CraftBlock;
8: astore_1
9: aload_1
10: invokeinterface #61,  1           // InterfaceMethod org/bukkit/block/Block.getType:()Lorg/bukkit/Material;
15: getstatic     #67                 // Field org/bukkit/Material.DISPENSER:Lorg/bukkit/Material;
18: if_acmpne     54
21: aload_0
22: invokevirtual #88                 // Method getWorld:()Lorg/bukkit/World;
25: checkcast     #90                 // class org/bukkit/craftbukkit/CraftWorld
28: astore_2
29: getstatic     #95                 // Field net/minecraft/world/level/block/Blocks.DISPENSER:Lnet/minecraft/world/level/block/Block;
32: checkcast     #97                 // class net/minecraft/world/level/block/DispenserBlock
35: astore_3
36: aload_3
37: aload_2
38: invokevirtual #101                // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
41: aload_0
42: invokevirtual #104                // Method getHandle:()Lnet/minecraft/world/level/block/state/BlockState;
45: aload_0
46: invokevirtual #108                // Method getPosition:()Lnet/minecraft/core/BlockPos;
49: invokevirtual #112                // Method net/minecraft/world/level/block/DispenserBlock.dispenseFrom:(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)V
52: iconst_1
53: ireturn
54: iconst_0
55: ireturn
```

## getBlockProjectileSource()Lorg/bukkit/projectiles/BlockProjectileSource;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftDispenser`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftDispenser.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #55                 // Method getBlock:()Lorg/bukkit/craftbukkit/block/CraftBlock;
4: astore_1
5: aload_1
6: invokeinterface #61,  1           // InterfaceMethod org/bukkit/block/Block.getType:()Lorg/bukkit/Material;
11: getstatic     #67                 // Field org/bukkit/Material.DISPENSER:Lorg/bukkit/Material;
14: if_acmpeq     19
17: aconst_null
18: areturn
19: new           #69                 // class org/bukkit/craftbukkit/projectiles/CraftBlockProjectileSource
22: dup
23: aload_0
24: invokevirtual #72                 // Method getTileEntityFromWorld:()Lnet/minecraft/world/level/block/entity/BlockEntity;
27: checkcast     #74                 // class net/minecraft/world/level/block/entity/DispenserBlockEntity
30: invokespecial #77                 // Method org/bukkit/craftbukkit/projectiles/CraftBlockProjectileSource."<init>":(Lnet/minecraft/world/level/block/entity/DispenserBlockEntity;)V
33: areturn
```

