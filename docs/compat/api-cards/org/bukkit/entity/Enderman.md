# org.bukkit.entity.Enderman

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getCarriedMaterial()Lorg/bukkit/material/MaterialData;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEnderman`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEnderman.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/EnderMan.getCarriedBlock()Lnet/minecraft/world/level/block/state/BlockState;` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/monster/EnderMan;
4: invokevirtual #35                 // Method net/minecraft/world/entity/monster/EnderMan.getCarriedBlock:()Lnet/minecraft/world/level/block/state/BlockState;
7: astore_1
8: aload_1
9: ifnonnull     22
12: getstatic     #41                 // Field org/bukkit/Material.AIR:Lorg/bukkit/Material;
15: iconst_0
16: invokevirtual #45                 // Method org/bukkit/Material.getNewData:(B)Lorg/bukkit/material/MaterialData;
19: goto          26
22: aload_1
23: invokestatic  #53                 // Method org/bukkit/craftbukkit/util/CraftMagicNumbers.getMaterial:(Lnet/minecraft/world/level/block/state/BlockState;)Lorg/bukkit/material/MaterialData;
26: areturn
```

## setCarriedMaterial(Lorg/bukkit/material/MaterialData;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEnderman`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEnderman.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/EnderMan.setCarriedBlock(Lnet/minecraft/world/level/block/state/BlockState;)V` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/monster/EnderMan;
4: aload_1
5: invokestatic  #72                 // Method org/bukkit/craftbukkit/util/CraftMagicNumbers.getBlock:(Lorg/bukkit/material/MaterialData;)Lnet/minecraft/world/level/block/state/BlockState;
8: invokevirtual #76                 // Method net/minecraft/world/entity/monster/EnderMan.setCarriedBlock:(Lnet/minecraft/world/level/block/state/BlockState;)V
11: return
```

