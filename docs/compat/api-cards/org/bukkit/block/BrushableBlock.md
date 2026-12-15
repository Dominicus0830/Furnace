# org.bukkit.block.BrushableBlock

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getItem()Lorg/bukkit/inventory/ItemStack;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBrushableBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBrushableBlock.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/BrushableBlockEntity.getItem()Lnet/minecraft/world/item/ItemStack;` — 없음

```
0: aload_0
1: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #34                 // class net/minecraft/world/level/block/entity/BrushableBlockEntity
7: invokevirtual #37                 // Method net/minecraft/world/level/block/entity/BrushableBlockEntity.getItem:()Lnet/minecraft/world/item/ItemStack;
10: invokestatic  #43                 // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asBukkitCopy:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/inventory/ItemStack;
13: areturn
```

## setItem(Lorg/bukkit/inventory/ItemStack;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBrushableBlock`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBrushableBlock.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #34                 // class net/minecraft/world/level/block/entity/BrushableBlockEntity
7: aload_1
8: invokestatic  #49                 // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
11: putfield      #53                 // Field net/minecraft/world/level/block/entity/BrushableBlockEntity.item:Lnet/minecraft/world/item/ItemStack;
14: return
```

