# org.bukkit.block.ShulkerBox

빠진 추상 멤버 1개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getColor()Lorg/bukkit/DyeColor;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftShulkerBox`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftShulkerBox.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/DyeColor.getId()I` — 구현

```
0: aload_0
1: invokevirtual #55                 // Method getType:()Lorg/bukkit/Material;
4: invokestatic  #61                 // Method org/bukkit/craftbukkit/block/CraftBlockType.bukkitToMinecraft:(Lorg/bukkit/Material;)Lnet/minecraft/world/level/block/Block;
7: checkcast     #63                 // class net/minecraft/world/level/block/ShulkerBoxBlock
10: getfield      #67                 // Field net/minecraft/world/level/block/ShulkerBoxBlock.color:Lnet/minecraft/world/item/DyeColor;
13: astore_1
14: aload_1
15: ifnonnull     22
18: aconst_null
19: goto          30
22: aload_1
23: invokevirtual #73                 // Method net/minecraft/world/item/DyeColor.getId:()I
26: i2b
27: invokestatic  #79                 // Method org/bukkit/DyeColor.getByWoolData:(B)Lorg/bukkit/DyeColor;
30: areturn
```

