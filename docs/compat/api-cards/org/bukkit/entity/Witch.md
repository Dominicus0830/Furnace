# org.bukkit.entity.Witch

빠진 추상 멤버 5개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getDrinkingPotion()Lorg/bukkit/inventory/ItemStack;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWitch`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWitch.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Witch.getMainHandItem()Lnet/minecraft/world/item/ItemStack;` — 없음

```
0: aload_0
1: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Witch;
4: invokevirtual #55                 // Method net/minecraft/world/entity/monster/Witch.getMainHandItem:()Lnet/minecraft/world/item/ItemStack;
7: invokestatic  #61                 // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asCraftMirror:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/craftbukkit/inventory/CraftItemStack;
10: areturn
```

## getPotionUseTimeLeft()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWitch`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWitch.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Witch;
4: getfield      #46                 // Field net/minecraft/world/entity/monster/Witch.usingTime:I
7: ireturn
```

## isDrinkingPotion()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWitch`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWitch.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Witch.isDrinkingPotion()Z` — 없음

```
0: aload_0
1: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Witch;
4: invokevirtual #40                 // Method net/minecraft/world/entity/monster/Witch.isDrinkingPotion:()Z
7: ireturn
```

## setDrinkingPotion(Lorg/bukkit/inventory/ItemStack;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWitch`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWitch.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Witch.setDrinkingPotion(Lnet/minecraft/world/item/ItemStack;)V` — 없음

```
0: aload_1
1: ifnull        24
4: aload_1
5: invokevirtual #69                 // Method org/bukkit/inventory/ItemStack.getType:()Lorg/bukkit/Material;
8: invokevirtual #74                 // Method org/bukkit/Material.isEmpty:()Z
11: ifne          24
14: aload_1
15: invokevirtual #69                 // Method org/bukkit/inventory/ItemStack.getType:()Lorg/bukkit/Material;
18: getstatic     #78                 // Field org/bukkit/Material.POTION:Lorg/bukkit/Material;
21: if_acmpne     28
24: iconst_1
25: goto          29
28: iconst_0
29: ldc           #80                 // String must be potion, air, or null
31: invokestatic  #86                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
34: aload_0
35: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Witch;
38: aload_1
39: invokestatic  #90                 // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
42: invokevirtual #93                 // Method net/minecraft/world/entity/monster/Witch.setDrinkingPotion:(Lnet/minecraft/world/item/ItemStack;)V
45: return
```

## setPotionUseTimeLeft(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftWitch`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftWitch.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Witch;
4: iload_1
5: putfield      #46                 // Field net/minecraft/world/entity/monster/Witch.usingTime:I
8: return
```

