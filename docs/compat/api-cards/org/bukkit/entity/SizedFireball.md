# org.bukkit.entity.SizedFireball

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getDisplayItem()Lorg/bukkit/inventory/ItemStack;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSizedFireball`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSizedFireball.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/Fireball.getItem()Lnet/minecraft/world/item/ItemStack;` — 없음
  - `net/minecraft/world/item/ItemStack.isEmpty()Z` — 구현

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/Fireball;
4: invokevirtual #30                 // Method net/minecraft/world/entity/projectile/Fireball.getItem:()Lnet/minecraft/world/item/ItemStack;
7: invokevirtual #36                 // Method net/minecraft/world/item/ItemStack.isEmpty:()Z
10: ifeq          24
13: new           #38                 // class org/bukkit/inventory/ItemStack
16: dup
17: getstatic     #44                 // Field org/bukkit/Material.FIRE_CHARGE:Lorg/bukkit/Material;
20: invokespecial #47                 // Method org/bukkit/inventory/ItemStack."<init>":(Lorg/bukkit/Material;)V
23: areturn
24: aload_0
25: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/Fireball;
28: invokevirtual #30                 // Method net/minecraft/world/entity/projectile/Fireball.getItem:()Lnet/minecraft/world/item/ItemStack;
31: invokestatic  #53                 // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asBukkitCopy:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/inventory/ItemStack;
34: areturn
```

## setDisplayItem(Lorg/bukkit/inventory/ItemStack;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSizedFireball`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSizedFireball.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/Fireball.setItem(Lnet/minecraft/world/item/ItemStack;)V` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/Fireball;
4: aload_1
5: invokestatic  #59                 // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
8: invokevirtual #63                 // Method net/minecraft/world/entity/projectile/Fireball.setItem:(Lnet/minecraft/world/item/ItemStack;)V
11: return
```

