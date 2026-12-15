# org.bukkit.generator.ChunkGenerator$ChunkData

빠진 추상 멤버 3개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getTypeAndData(III)Lorg/bukkit/material/MaterialData;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.generator.CraftChunkData`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/generator/CraftChunkData.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iload_1
2: iload_2
3: iload_3
4: invokevirtual #141                // Method getTypeId:(III)Lnet/minecraft/world/level/block/state/BlockState;
7: invokestatic  #153                // Method org/bukkit/craftbukkit/util/CraftMagicNumbers.getMaterial:(Lnet/minecraft/world/level/block/state/BlockState;)Lorg/bukkit/material/MaterialData;
10: areturn
```

## setBlock(IIILorg/bukkit/material/MaterialData;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.generator.CraftChunkData`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/generator/CraftChunkData.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iload_1
2: iload_2
3: iload_3
4: aload         4
6: invokestatic  #108                // Method org/bukkit/craftbukkit/util/CraftMagicNumbers.getBlock:(Lorg/bukkit/material/MaterialData;)Lnet/minecraft/world/level/block/state/BlockState;
9: invokevirtual #111                // Method setBlock:(IIILnet/minecraft/world/level/block/state/BlockState;)V
12: return
```

## setRegion(IIIIIILorg/bukkit/material/MaterialData;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.generator.CraftChunkData`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/generator/CraftChunkData.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iload_1
2: iload_2
3: iload_3
4: iload         4
6: iload         5
8: iload         6
10: aload         7
12: invokestatic  #108                // Method org/bukkit/craftbukkit/util/CraftMagicNumbers.getBlock:(Lorg/bukkit/material/MaterialData;)Lnet/minecraft/world/level/block/state/BlockState;
15: invokevirtual #135                // Method setRegion:(IIIIIILnet/minecraft/world/level/block/state/BlockState;)V
18: return
```

