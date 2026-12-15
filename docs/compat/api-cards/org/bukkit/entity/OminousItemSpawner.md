# org.bukkit.entity.OminousItemSpawner

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getItem()Lorg/bukkit/inventory/ItemStack;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftOminousItemSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftOminousItemSpawner.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/OminousItemSpawner.getItem()Lnet/minecraft/world/item/ItemStack;` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/OminousItemSpawner;
4: invokevirtual #36                 // Method net/minecraft/world/entity/OminousItemSpawner.getItem:()Lnet/minecraft/world/item/ItemStack;
7: invokestatic  #42                 // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asBukkitCopy:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/inventory/ItemStack;
10: areturn
```

## getSpawnItemAfterTicks()J

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftOminousItemSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftOminousItemSpawner.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/OminousItemSpawner;
4: getfield      #59                 // Field net/minecraft/world/entity/OminousItemSpawner.spawnItemAfterTicks:J
7: lreturn
```

## setItem(Lorg/bukkit/inventory/ItemStack;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftOminousItemSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftOminousItemSpawner.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/OminousItemSpawner.setItem(Lnet/minecraft/world/item/ItemStack;)V` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/OminousItemSpawner;
4: aload_1
5: invokestatic  #48                 // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
8: invokevirtual #51                 // Method net/minecraft/world/entity/OminousItemSpawner.setItem:(Lnet/minecraft/world/item/ItemStack;)V
11: return
```

## setSpawnItemAfterTicks(J)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftOminousItemSpawner`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftOminousItemSpawner.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/OminousItemSpawner;
4: lload_1
5: putfield      #59                 // Field net/minecraft/world/entity/OminousItemSpawner.spawnItemAfterTicks:J
8: return
```

