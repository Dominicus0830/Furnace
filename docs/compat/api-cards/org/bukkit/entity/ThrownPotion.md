# org.bukkit.entity.ThrownPotion

빠진 추상 멤버 6개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getEffects()Ljava/util/Collection;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftThrownPotion`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftThrownPotion.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/ThrownPotion.getItem()Lnet/minecraft/world/item/ItemStack;` — 없음
  - `net/minecraft/world/item/ItemStack.getOrDefault(Lnet/minecraft/core/component/DataComponentType;Ljava/lang/Object;)Ljava/lang/Object;` — 구현
  - `net/minecraft/world/item/alchemy/PotionContents.getAllEffects()Ljava/lang/Iterable;` — 클래스 없음

```
0: invokestatic  #39                 // Method com/google/common/collect/ImmutableList.builder:()Lcom/google/common/collect/ImmutableList$Builder;
3: astore_1
4: aload_0
5: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ThrownPotion;
8: invokevirtual #49                 // Method net/minecraft/world/entity/projectile/ThrownPotion.getItem:()Lnet/minecraft/world/item/ItemStack;
11: getstatic     #55                 // Field net/minecraft/core/component/DataComponents.POTION_CONTENTS:Lnet/minecraft/core/component/DataComponentType;
14: getstatic     #61                 // Field net/minecraft/world/item/alchemy/PotionContents.EMPTY:Lnet/minecraft/world/item/alchemy/PotionContents;
17: invokevirtual #67                 // Method net/minecraft/world/item/ItemStack.getOrDefault:(Lnet/minecraft/core/component/DataComponentType;Ljava/lang/Object;)Ljava/lang/Object;
20: checkcast     #57                 // class net/minecraft/world/item/alchemy/PotionContents
23: invokevirtual #71                 // Method net/minecraft/world/item/alchemy/PotionContents.getAllEffects:()Ljava/lang/Iterable;
26: invokeinterface #77,  1           // InterfaceMethod java/lang/Iterable.iterator:()Ljava/util/Iterator;
31: astore_2
32: aload_2
33: invokeinterface #83,  1           // InterfaceMethod java/util/Iterator.hasNext:()Z
38: ifeq          63
41: aload_2
42: invokeinterface #87,  1           // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
47: checkcast     #89                 // class net/minecraft/world/effect/MobEffectInstance
50: astore_3
51: aload_1
52: aload_3
53: invokestatic  #95                 // Method org/bukkit/craftbukkit/potion/CraftPotionUtil.toBukkit:(Lnet/minecraft/world/effect/MobEffectInstance;)Lorg/bukkit/potion/PotionEffect;
56: invokevirtual #99                 // Method com/google/common/collect/ImmutableList$Builder.add:(Ljava/lang/Object;)Lcom/google/common/collect/ImmutableList$Builder;
59: pop
60: goto          32
63: aload_1
64: invokevirtual #103                // Method com/google/common/collect/ImmutableList$Builder.build:()Lcom/google/common/collect/ImmutableList;
67: areturn
```

## getItem()Lorg/bukkit/inventory/ItemStack;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftThrownPotion`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftThrownPotion.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/ThrownPotion.getItem()Lnet/minecraft/world/item/ItemStack;` — 없음

```
0: aload_0
1: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ThrownPotion;
4: invokevirtual #49                 // Method net/minecraft/world/entity/projectile/ThrownPotion.getItem:()Lnet/minecraft/world/item/ItemStack;
7: invokestatic  #114                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asBukkitCopy:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/inventory/ItemStack;
10: areturn
```

## getPotionMeta()Lorg/bukkit/inventory/meta/PotionMeta;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftThrownPotion`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftThrownPotion.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/ThrownPotion.getItem()Lnet/minecraft/world/item/ItemStack;` — 없음

```
0: aload_0
1: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ThrownPotion;
4: invokevirtual #49                 // Method net/minecraft/world/entity/projectile/ThrownPotion.getItem:()Lnet/minecraft/world/item/ItemStack;
7: getstatic     #163                // Field org/bukkit/inventory/ItemType.SPLASH_POTION:Lorg/bukkit/inventory/ItemType$Typed;
10: invokestatic  #167                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.getItemMeta:(Lnet/minecraft/world/item/ItemStack;Lorg/bukkit/inventory/ItemType;)Lorg/bukkit/inventory/meta/ItemMeta;
13: checkcast     #145                // class org/bukkit/inventory/meta/PotionMeta
16: areturn
```

## setItem(Lorg/bukkit/inventory/ItemStack;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftThrownPotion`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftThrownPotion.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/ThrownPotion.setItem(Lnet/minecraft/world/item/ItemStack;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #118                // String ItemStack cannot be null
11: invokestatic  #124                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_1
15: invokevirtual #130                // Method org/bukkit/inventory/ItemStack.getType:()Lorg/bukkit/Material;
18: getstatic     #136                // Field org/bukkit/Material.LINGERING_POTION:Lorg/bukkit/Material;
21: if_acmpeq     34
24: aload_1
25: invokevirtual #130                // Method org/bukkit/inventory/ItemStack.getType:()Lorg/bukkit/Material;
28: getstatic     #139                // Field org/bukkit/Material.SPLASH_POTION:Lorg/bukkit/Material;
31: if_acmpne     38
34: aconst_null
35: goto          42
38: aload_0
39: invokevirtual #143                // Method getPotionMeta:()Lorg/bukkit/inventory/meta/PotionMeta;
42: astore_2
43: aload_0
44: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ThrownPotion;
47: aload_1
48: invokestatic  #149                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
51: invokevirtual #152                // Method net/minecraft/world/entity/projectile/ThrownPotion.setItem:(Lnet/minecraft/world/item/ItemStack;)V
54: aload_2
55: ifnull        63
58: aload_0
59: aload_2
60: invokevirtual #156                // Method setPotionMeta:(Lorg/bukkit/inventory/meta/PotionMeta;)V
63: return
```

## setPotionMeta(Lorg/bukkit/inventory/meta/PotionMeta;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftThrownPotion`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftThrownPotion.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/ThrownPotion.getItem()Lnet/minecraft/world/item/ItemStack;` — 없음
  - `net/minecraft/world/entity/projectile/ThrownPotion.setItem(Lnet/minecraft/world/item/ItemStack;)V` — 없음

```
0: aload_0
1: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ThrownPotion;
4: invokevirtual #49                 // Method net/minecraft/world/entity/projectile/ThrownPotion.getItem:()Lnet/minecraft/world/item/ItemStack;
7: astore_2
8: aload_2
9: aload_1
10: invokestatic  #171                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.applyMetaToItem:(Lnet/minecraft/world/item/ItemStack;Lorg/bukkit/inventory/meta/ItemMeta;)V
13: aload_0
14: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ThrownPotion;
17: aload_2
18: invokevirtual #152                // Method net/minecraft/world/entity/projectile/ThrownPotion.setItem:(Lnet/minecraft/world/item/ItemStack;)V
21: return
```

## splash()V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftThrownPotion`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftThrownPotion.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/ThrownPotion.splash(Lnet/minecraft/world/phys/HitResult;)V` — 없음

```
0: aload_0
1: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/ThrownPotion;
4: aconst_null
5: invokevirtual #177                // Method net/minecraft/world/entity/projectile/ThrownPotion.splash:(Lnet/minecraft/world/phys/HitResult;)V
8: return
```

