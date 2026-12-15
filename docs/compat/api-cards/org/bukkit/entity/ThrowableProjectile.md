# org.bukkit.entity.ThrowableProjectile

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getItem()Lorg/bukkit/inventory/ItemStack;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftThrowableProjectile`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftThrowableProjectile.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/ThrowableItemProjectile.getItem()Lnet/minecraft/world/item/ItemStack;` — 없음
  - `net/minecraft/world/item/ItemStack.isEmpty()Z` — 구현
  - `net/minecraft/world/entity/projectile/ThrowableItemProjectile.getDefaultItemPublic()Lnet/minecraft/world/item/Item;` — 없음
  - `net/minecraft/world/item/ItemStack.<init>(Lnet/minecraft/world/level/ItemLike;)V` — 구현

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ThrowableItemProjectile;
4: invokevirtual #29                 // Method net/minecraft/world/entity/projectile/ThrowableItemProjectile.getItem:()Lnet/minecraft/world/item/ItemStack;
7: invokevirtual #35                 // Method net/minecraft/world/item/ItemStack.isEmpty:()Z
10: ifeq          31
13: new           #31                 // class net/minecraft/world/item/ItemStack
16: dup
17: aload_0
18: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ThrowableItemProjectile;
21: invokevirtual #39                 // Method net/minecraft/world/entity/projectile/ThrowableItemProjectile.getDefaultItemPublic:()Lnet/minecraft/world/item/Item;
24: invokespecial #42                 // Method net/minecraft/world/item/ItemStack."<init>":(Lnet/minecraft/world/level/ItemLike;)V
27: invokestatic  #48                 // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asBukkitCopy:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/inventory/ItemStack;
30: areturn
31: aload_0
32: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ThrowableItemProjectile;
35: invokevirtual #29                 // Method net/minecraft/world/entity/projectile/ThrowableItemProjectile.getItem:()Lnet/minecraft/world/item/ItemStack;
38: invokestatic  #48                 // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asBukkitCopy:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/inventory/ItemStack;
41: areturn
```

## setItem(Lorg/bukkit/inventory/ItemStack;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftThrowableProjectile`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftThrowableProjectile.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/ThrowableItemProjectile.setItem(Lnet/minecraft/world/item/ItemStack;)V` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ThrowableItemProjectile;
4: aload_1
5: invokestatic  #54                 // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
8: invokevirtual #57                 // Method net/minecraft/world/entity/projectile/ThrowableItemProjectile.setItem:(Lnet/minecraft/world/item/ItemStack;)V
11: return
```

