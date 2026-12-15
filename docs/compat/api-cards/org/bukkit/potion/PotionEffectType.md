# org.bukkit.potion.PotionEffectType

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getAttributeModifierAmount(Lorg/bukkit/attribute/Attribute;I)D

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.potion.CraftPotionEffectType`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/potion/CraftPotionEffectType.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/effect/MobEffect$AttributeTemplate.create(I)Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;` — 클래스 없음
  - `net/minecraft/world/entity/ai/attributes/AttributeModifier.amount()D` — 구현

```
0: iload_2
1: iflt          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #275                // String effectAmplifier must be greater than or equal to 0
12: invokestatic  #281                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: invokestatic  #286                // Method org/bukkit/craftbukkit/attribute/CraftAttribute.bukkitToMinecraftHolder:(Lorg/bukkit/attribute/Attribute;)Lnet/minecraft/core/Holder;
19: astore_3
20: aload_0
21: getfield      #86                 // Field handle:Lnet/minecraft/world/effect/MobEffect;
24: getfield      #239                // Field net/minecraft/world/effect/MobEffect.attributeModifiers:Ljava/util/Map;
27: aload_3
28: invokeinterface #290,  2          // InterfaceMethod java/util/Map.containsKey:(Ljava/lang/Object;)Z
33: aload_1
34: invokestatic  #294                // Method java/lang/String.valueOf:(Ljava/lang/Object;)Ljava/lang/String;
37: aload_0
38: invokevirtual #180                // Method getKey:()Lorg/bukkit/NamespacedKey;
41: invokestatic  #294                // Method java/lang/String.valueOf:(Ljava/lang/Object;)Ljava/lang/String;
44: invokedynamic #306,  0            // InvokeDynamic #1:makeConcatWithConstants:(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
49: invokestatic  #281                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
52: aload_0
53: getfield      #86                 // Field handle:Lnet/minecraft/world/effect/MobEffect;
56: getfield      #239                // Field net/minecraft/world/effect/MobEffect.attributeModifiers:Ljava/util/Map;
59: aload_3
60: invokeinterface #310,  2          // InterfaceMethod java/util/Map.get:(Ljava/lang/Object;)Ljava/lang/Object;
65: checkcast     #14                 // class net/minecraft/world/effect/MobEffect$AttributeTemplate
68: iload_2
69: invokevirtual #314                // Method net/minecraft/world/effect/MobEffect$AttributeTemplate.create:(I)Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;
72: invokevirtual #319                // Method net/minecraft/world/entity/ai/attributes/AttributeModifier.amount:()D
75: dreturn
```

## getColor()Lorg/bukkit/Color;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.potion.CraftPotionEffectType`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/potion/CraftPotionEffectType.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/effect/MobEffect.getColor()I` — 구현

```
0: aload_0
1: getfield      #86                 // Field handle:Lnet/minecraft/world/effect/MobEffect;
4: invokevirtual #219                // Method net/minecraft/world/effect/MobEffect.getColor:()I
7: invokestatic  #225                // Method org/bukkit/Color.fromRGB:(I)Lorg/bukkit/Color;
10: areturn
```

## getEffectAttributes()Ljava/util/Map;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.potion.CraftPotionEffectType`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/potion/CraftPotionEffectType.java`
- 부르는 NMS 메서드: 없음

```
0: new           #234                // class java/util/HashMap
3: dup
4: invokespecial #235                // Method java/util/HashMap."<init>":()V
7: astore_1
8: aload_0
9: getfield      #86                 // Field handle:Lnet/minecraft/world/effect/MobEffect;
12: getfield      #239                // Field net/minecraft/world/effect/MobEffect.attributeModifiers:Ljava/util/Map;
15: aload_1
16: invokedynamic #259,  0            // InvokeDynamic #0:accept:(Ljava/util/Map;)Ljava/util/function/BiConsumer;
21: invokeinterface #265,  2          // InterfaceMethod java/util/Map.forEach:(Ljava/util/function/BiConsumer;)V
26: aload_1
27: invokestatic  #269                // InterfaceMethod java/util/Map.copyOf:(Ljava/util/Map;)Ljava/util/Map;
30: areturn
```

## getEffectCategory()Lorg/bukkit/potion/PotionEffectType$Category;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.potion.CraftPotionEffectType`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/potion/CraftPotionEffectType.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/effect/MobEffect.getCategory()Lnet/minecraft/world/effect/MobEffectCategory;` — 구현

```
0: aload_0
1: getfield      #86                 // Field handle:Lnet/minecraft/world/effect/MobEffect;
4: invokevirtual #210                // Method net/minecraft/world/effect/MobEffect.getCategory:()Lnet/minecraft/world/effect/MobEffectCategory;
7: invokestatic  #330                // Method fromNMS:(Lnet/minecraft/world/effect/MobEffectCategory;)Lorg/bukkit/potion/PotionEffectType$Category;
10: areturn
```

