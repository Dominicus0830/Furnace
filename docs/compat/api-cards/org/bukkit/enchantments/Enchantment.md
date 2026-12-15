# org.bukkit.enchantments.Enchantment

빠진 추상 멤버 7개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getDamageIncrease(ILorg/bukkit/entity/EntityCategory;)F

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.enchantments.CraftEnchantment`
- 고칠 파일: `(compat 에 같은 이름 파일 없음: 새로 만들 것)`
- 부르는 NMS 메서드: 없음

```
0: new           #161                // class java/lang/UnsupportedOperationException
3: dup
4: ldc_w         #383                // String Enchantments are based on complex effect maps since 1.21, cannot compute a simple damage increase
7: invokespecial #166                // Method java/lang/UnsupportedOperationException."<init>":(Ljava/lang/String;)V
10: athrow
```

## getDamageIncrease(ILorg/bukkit/entity/EntityType;)F

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.enchantments.CraftEnchantment`
- 고칠 파일: `(compat 에 같은 이름 파일 없음: 새로 만들 것)`
- 부르는 NMS 메서드: 없음

```
0: new           #161                // class java/lang/UnsupportedOperationException
3: dup
4: ldc_w         #383                // String Enchantments are based on complex effect maps since 1.21, cannot compute a simple damage increase
7: invokespecial #166                // Method java/lang/UnsupportedOperationException."<init>":(Ljava/lang/String;)V
10: athrow
```

## getExclusiveWith()Lio/papermc/paper/registry/set/RegistryKeySet;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.enchantments.CraftEnchantment`
- 고칠 파일: `(compat 에 같은 이름 파일 없음: 새로 만들 것)`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/core/Holder.value()Ljava/lang/Object;` — 구현
  - `net/minecraft/world/item/enchantment/Enchantment.exclusiveSet()Lnet/minecraft/core/HolderSet;` — 구현

```
0: getstatic     #490                // Field io/papermc/paper/registry/RegistryKey.ENCHANTMENT:Lio/papermc/paper/registry/RegistryKey;
3: aload_0
4: getfield      #143                // Field handle:Lnet/minecraft/core/Holder;
7: invokeinterface #55,  1           // InterfaceMethod net/minecraft/core/Holder.value:()Ljava/lang/Object;
12: checkcast     #12                 // class net/minecraft/world/item/enchantment/Enchantment
15: invokevirtual #493                // Method net/minecraft/world/item/enchantment/Enchantment.exclusiveSet:()Lnet/minecraft/core/HolderSet;
18: invokestatic  #459                // Method io/papermc/paper/registry/set/PaperRegistrySets.convertToApi:(Lio/papermc/paper/registry/RegistryKey;Lnet/minecraft/core/HolderSet;)Lio/papermc/paper/registry/set/RegistryKeySet;
21: areturn
```

## getItemTarget()Lorg/bukkit/enchantments/EnchantmentTarget;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.enchantments.CraftEnchantment`
- 고칠 파일: `(compat 에 같은 이름 파일 없음: 새로 만들 것)`
- 부르는 NMS 메서드: 없음

```
0: new           #161                // class java/lang/UnsupportedOperationException
3: dup
4: ldc           #163                // String Method no longer applicable. Use Tags instead.
6: invokespecial #166                // Method java/lang/UnsupportedOperationException."<init>":(Ljava/lang/String;)V
9: athrow
```

## getPrimaryItems()Lio/papermc/paper/registry/set/RegistryKeySet;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.enchantments.CraftEnchantment`
- 고칠 파일: `(compat 에 같은 이름 파일 없음: 새로 만들 것)`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/core/Holder.value()Ljava/lang/Object;` — 구현
  - `net/minecraft/world/item/enchantment/Enchantment.definition()Lnet/minecraft/world/item/enchantment/Enchantment$EnchantmentDefinition;` — 구현
  - `net/minecraft/world/item/enchantment/Enchantment$EnchantmentDefinition.primaryItems()Ljava/util/Optional;` — 구현

```
0: aload_0
1: getfield      #143                // Field handle:Lnet/minecraft/core/Holder;
4: invokeinterface #55,  1           // InterfaceMethod net/minecraft/core/Holder.value:()Ljava/lang/Object;
9: checkcast     #12                 // class net/minecraft/world/item/enchantment/Enchantment
12: invokevirtual #360                // Method net/minecraft/world/item/enchantment/Enchantment.definition:()Lnet/minecraft/world/item/enchantment/Enchantment$EnchantmentDefinition;
15: invokevirtual #464                // Method net/minecraft/world/item/enchantment/Enchantment$EnchantmentDefinition.primaryItems:()Ljava/util/Optional;
18: astore_1
19: aload_1
20: invokedynamic #471,  0            // InvokeDynamic #1:apply:()Ljava/util/function/Function;
25: invokevirtual #476                // Method java/util/Optional.map:(Ljava/util/function/Function;)Ljava/util/Optional;
28: aconst_null
29: invokevirtual #479                // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
32: checkcast     #481                // class io/papermc/paper/registry/set/RegistryKeySet
35: areturn
```

## getRarity()Lio/papermc/paper/enchantments/EnchantmentRarity;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.enchantments.CraftEnchantment`
- 고칠 파일: `(compat 에 같은 이름 파일 없음: 새로 만들 것)`
- 부르는 NMS 메서드: 없음

```
0: new           #161                // class java/lang/UnsupportedOperationException
3: dup
4: ldc_w         #379                // String Enchantments don\'t have a rarity anymore in 1.20.5+.
7: invokespecial #166                // Method java/lang/UnsupportedOperationException."<init>":(Ljava/lang/String;)V
10: athrow
```

## getSupportedItems()Lio/papermc/paper/registry/set/RegistryKeySet;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.enchantments.CraftEnchantment`
- 고칠 파일: `(compat 에 같은 이름 파일 없음: 새로 만들 것)`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/core/Holder.value()Ljava/lang/Object;` — 구현
  - `net/minecraft/world/item/enchantment/Enchantment.getSupportedItems()Lnet/minecraft/core/HolderSet;` — 없음

```
0: getstatic     #450                // Field io/papermc/paper/registry/RegistryKey.ITEM:Lio/papermc/paper/registry/RegistryKey;
3: aload_0
4: getfield      #143                // Field handle:Lnet/minecraft/core/Holder;
7: invokeinterface #55,  1           // InterfaceMethod net/minecraft/core/Holder.value:()Ljava/lang/Object;
12: checkcast     #12                 // class net/minecraft/world/item/enchantment/Enchantment
15: invokevirtual #453                // Method net/minecraft/world/item/enchantment/Enchantment.getSupportedItems:()Lnet/minecraft/core/HolderSet;
18: invokestatic  #459                // Method io/papermc/paper/registry/set/PaperRegistrySets.convertToApi:(Lio/papermc/paper/registry/RegistryKey;Lnet/minecraft/core/HolderSet;)Lio/papermc/paper/registry/set/RegistryKeySet;
21: areturn
```

