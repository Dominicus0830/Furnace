# org.bukkit.entity.Arrow

빠진 추상 멤버 12개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## addCustomEffect(Lorg/bukkit/potion/PotionEffect;Z)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/Arrow.addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)V` — 없음

```
0: aload_0
1: aload_1
2: invokevirtual #49                 // Method org/bukkit/potion/PotionEffect.getType:()Lorg/bukkit/potion/PotionEffectType;
5: invokevirtual #53                 // Method hasCustomEffect:(Lorg/bukkit/potion/PotionEffectType;)Z
8: ifeq          26
11: iload_2
12: ifne          17
15: iconst_0
16: ireturn
17: aload_0
18: aload_1
19: invokevirtual #49                 // Method org/bukkit/potion/PotionEffect.getType:()Lorg/bukkit/potion/PotionEffectType;
22: invokevirtual #56                 // Method removeCustomEffect:(Lorg/bukkit/potion/PotionEffectType;)Z
25: pop
26: aload_0
27: invokevirtual #58                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/Arrow;
30: aload_1
31: invokestatic  #64                 // Method org/bukkit/craftbukkit/potion/CraftPotionUtil.fromBukkit:(Lorg/bukkit/potion/PotionEffect;)Lnet/minecraft/world/effect/MobEffectInstance;
34: invokevirtual #68                 // Method net/minecraft/world/entity/projectile/Arrow.addEffect:(Lnet/minecraft/world/effect/MobEffectInstance;)V
37: iconst_1
38: ireturn
```

## clearCustomEffects()V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/Arrow.getPotionContents()Lnet/minecraft/world/item/alchemy/PotionContents;` — 없음
  - `net/minecraft/world/item/alchemy/PotionContents.potion()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/item/alchemy/PotionContents.customColor()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/item/alchemy/PotionContents.<init>(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/List;)V` — 클래스 없음
  - `net/minecraft/world/entity/projectile/Arrow.setPotionContents(Lnet/minecraft/world/item/alchemy/PotionContents;)V` — 없음

```
0: aload_0
1: invokevirtual #58                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/Arrow;
4: invokevirtual #78                 // Method net/minecraft/world/entity/projectile/Arrow.getPotionContents:()Lnet/minecraft/world/item/alchemy/PotionContents;
7: astore_1
8: aload_0
9: invokevirtual #58                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/Arrow;
12: new           #80                 // class net/minecraft/world/item/alchemy/PotionContents
15: dup
16: aload_1
17: invokevirtual #84                 // Method net/minecraft/world/item/alchemy/PotionContents.potion:()Ljava/util/Optional;
20: aload_1
21: invokevirtual #87                 // Method net/minecraft/world/item/alchemy/PotionContents.customColor:()Ljava/util/Optional;
24: invokestatic  #93                 // InterfaceMethod java/util/List.of:()Ljava/util/List;
27: invokespecial #96                 // Method net/minecraft/world/item/alchemy/PotionContents."<init>":(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/List;)V
30: invokevirtual #100                // Method net/minecraft/world/entity/projectile/Arrow.setPotionContents:(Lnet/minecraft/world/item/alchemy/PotionContents;)V
33: return
```

## getBasePotionData()Lorg/bukkit/potion/PotionData;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftArrow.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #215                // Method getBasePotionType:()Lorg/bukkit/potion/PotionType;
4: invokestatic  #218                // Method org/bukkit/craftbukkit/potion/CraftPotionUtil.toBukkit:(Lorg/bukkit/potion/PotionType;)Lorg/bukkit/potion/PotionData;
7: areturn
```

## getBasePotionType()Lorg/bukkit/potion/PotionType;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/Arrow.getPotionContents()Lnet/minecraft/world/item/alchemy/PotionContents;` — 없음
  - `net/minecraft/world/item/alchemy/PotionContents.potion()Ljava/util/Optional;` — 클래스 없음

```
0: aload_0
1: invokevirtual #58                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/Arrow;
4: invokevirtual #78                 // Method net/minecraft/world/entity/projectile/Arrow.getPotionContents:()Lnet/minecraft/world/item/alchemy/PotionContents;
7: invokevirtual #84                 // Method net/minecraft/world/item/alchemy/PotionContents.potion:()Ljava/util/Optional;
10: invokedynamic #246,  0            // InvokeDynamic #1:apply:()Ljava/util/function/Function;
15: invokevirtual #250                // Method java/util/Optional.map:(Ljava/util/function/Function;)Ljava/util/Optional;
18: aconst_null
19: invokevirtual #253                // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
22: checkcast     #255                // class org/bukkit/potion/PotionType
25: areturn
```

## getColor()Lorg/bukkit/Color;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/Arrow.getColor()I` — 없음

```
0: aload_0
1: invokevirtual #58                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/Arrow;
4: invokevirtual #280                // Method net/minecraft/world/entity/projectile/Arrow.getColor:()I
7: istore_1
8: iload_1
9: iconst_m1
10: if_icmpne     15
13: aconst_null
14: areturn
15: iload_1
16: invokestatic  #284                // Method org/bukkit/Color.fromARGB:(I)Lorg/bukkit/Color;
19: areturn
```

## getCustomEffects()Ljava/util/List;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/Arrow.getPotionContents()Lnet/minecraft/world/item/alchemy/PotionContents;` — 없음
  - `net/minecraft/world/item/alchemy/PotionContents.customEffects()Ljava/util/List;` — 클래스 없음

```
0: invokestatic  #108                // Method com/google/common/collect/ImmutableList.builder:()Lcom/google/common/collect/ImmutableList$Builder;
3: astore_1
4: aload_0
5: invokevirtual #58                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/Arrow;
8: invokevirtual #78                 // Method net/minecraft/world/entity/projectile/Arrow.getPotionContents:()Lnet/minecraft/world/item/alchemy/PotionContents;
11: invokevirtual #111                // Method net/minecraft/world/item/alchemy/PotionContents.customEffects:()Ljava/util/List;
14: invokeinterface #115,  1          // InterfaceMethod java/util/List.iterator:()Ljava/util/Iterator;
19: astore_2
20: aload_2
21: invokeinterface #121,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
26: ifeq          51
29: aload_2
30: invokeinterface #125,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
35: checkcast     #127                // class net/minecraft/world/effect/MobEffectInstance
38: astore_3
39: aload_1
40: aload_3
41: invokestatic  #131                // Method org/bukkit/craftbukkit/potion/CraftPotionUtil.toBukkit:(Lnet/minecraft/world/effect/MobEffectInstance;)Lorg/bukkit/potion/PotionEffect;
44: invokevirtual #135                // Method com/google/common/collect/ImmutableList$Builder.add:(Ljava/lang/Object;)Lcom/google/common/collect/ImmutableList$Builder;
47: pop
48: goto          20
51: aload_1
52: invokevirtual #139                // Method com/google/common/collect/ImmutableList$Builder.build:()Lcom/google/common/collect/ImmutableList;
55: areturn
```

## hasCustomEffect(Lorg/bukkit/potion/PotionEffectType;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/Arrow.getPotionContents()Lnet/minecraft/world/item/alchemy/PotionContents;` — 없음
  - `net/minecraft/world/item/alchemy/PotionContents.customEffects()Ljava/util/List;` — 클래스 없음
  - `net/minecraft/world/effect/MobEffectInstance.getEffect()Lnet/minecraft/core/Holder;` — 구현

```
0: aload_0
1: invokevirtual #58                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/Arrow;
4: invokevirtual #78                 // Method net/minecraft/world/entity/projectile/Arrow.getPotionContents:()Lnet/minecraft/world/item/alchemy/PotionContents;
7: invokevirtual #111                // Method net/minecraft/world/item/alchemy/PotionContents.customEffects:()Ljava/util/List;
10: invokeinterface #115,  1          // InterfaceMethod java/util/List.iterator:()Ljava/util/Iterator;
15: astore_2
16: aload_2
17: invokeinterface #121,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
22: ifeq          51
25: aload_2
26: invokeinterface #125,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
31: checkcast     #127                // class net/minecraft/world/effect/MobEffectInstance
34: astore_3
35: aload_3
36: invokevirtual #146                // Method net/minecraft/world/effect/MobEffectInstance.getEffect:()Lnet/minecraft/core/Holder;
39: aload_1
40: invokestatic  #150                // Method org/bukkit/craftbukkit/potion/CraftPotionUtil.equals:(Lnet/minecraft/core/Holder;Lorg/bukkit/potion/PotionEffectType;)Z
43: ifeq          48
46: iconst_1
47: ireturn
48: goto          16
51: iconst_0
52: ireturn
```

## hasCustomEffects()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/Arrow.getPotionContents()Lnet/minecraft/world/item/alchemy/PotionContents;` — 없음
  - `net/minecraft/world/item/alchemy/PotionContents.customEffects()Ljava/util/List;` — 클래스 없음

```
0: aload_0
1: invokevirtual #58                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/Arrow;
4: invokevirtual #78                 // Method net/minecraft/world/entity/projectile/Arrow.getPotionContents:()Lnet/minecraft/world/item/alchemy/PotionContents;
7: invokevirtual #111                // Method net/minecraft/world/item/alchemy/PotionContents.customEffects:()Ljava/util/List;
10: invokeinterface #156,  1          // InterfaceMethod java/util/List.isEmpty:()Z
15: ifne          22
18: iconst_1
19: goto          23
22: iconst_0
23: ireturn
```

## removeCustomEffect(Lorg/bukkit/potion/PotionEffectType;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/Arrow.getPotionContents()Lnet/minecraft/world/item/alchemy/PotionContents;` — 없음
  - `net/minecraft/world/item/alchemy/PotionContents.potion()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/item/alchemy/PotionContents.customColor()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/item/alchemy/PotionContents.customEffects()Ljava/util/List;` — 클래스 없음
  - `net/minecraft/world/item/alchemy/PotionContents.<init>(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/List;)V` — 클래스 없음
  - `net/minecraft/world/entity/projectile/Arrow.setPotionContents(Lnet/minecraft/world/item/alchemy/PotionContents;)V` — 없음

```
0: aload_0
1: aload_1
2: invokevirtual #53                 // Method hasCustomEffect:(Lorg/bukkit/potion/PotionEffectType;)Z
5: ifne          10
8: iconst_0
9: ireturn
10: aload_1
11: invokestatic  #162                // Method org/bukkit/craftbukkit/potion/CraftPotionEffectType.bukkitToMinecraftHolder:(Lorg/bukkit/potion/PotionEffectType;)Lnet/minecraft/core/Holder;
14: astore_2
15: aload_0
16: invokevirtual #58                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/Arrow;
19: invokevirtual #78                 // Method net/minecraft/world/entity/projectile/Arrow.getPotionContents:()Lnet/minecraft/world/item/alchemy/PotionContents;
22: astore_3
23: aload_0
24: invokevirtual #58                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/Arrow;
27: new           #80                 // class net/minecraft/world/item/alchemy/PotionContents
30: dup
31: aload_3
32: invokevirtual #84                 // Method net/minecraft/world/item/alchemy/PotionContents.potion:()Ljava/util/Optional;
35: aload_3
36: invokevirtual #87                 // Method net/minecraft/world/item/alchemy/PotionContents.customColor:()Ljava/util/Optional;
39: aload_3
40: invokevirtual #111                // Method net/minecraft/world/item/alchemy/PotionContents.customEffects:()Ljava/util/List;
43: invokeinterface #166,  1          // InterfaceMethod java/util/List.stream:()Ljava/util/stream/Stream;
48: aload_2
49: invokedynamic #186,  0            // InvokeDynamic #0:test:(Lnet/minecraft/core/Holder;)Ljava/util/function/Predicate;
54: invokeinterface #192,  2          // InterfaceMethod java/util/stream/Stream.filter:(Ljava/util/function/Predicate;)Ljava/util/stream/Stream;
59: invokeinterface #195,  1          // InterfaceMethod java/util/stream/Stream.toList:()Ljava/util/List;
64: invokespecial #96                 // Method net/minecraft/world/item/alchemy/PotionContents."<init>":(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/List;)V
67: invokevirtual #100                // Method net/minecraft/world/entity/projectile/Arrow.setPotionContents:(Lnet/minecraft/world/item/alchemy/PotionContents;)V
70: iconst_1
71: ireturn
```

## setBasePotionData(Lorg/bukkit/potion/PotionData;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftArrow.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: invokestatic  #203                // Method org/bukkit/craftbukkit/potion/CraftPotionUtil.fromBukkit:(Lorg/bukkit/potion/PotionData;)Lorg/bukkit/potion/PotionType;
5: invokevirtual #207                // Method setBasePotionType:(Lorg/bukkit/potion/PotionType;)V
8: return
```

## setBasePotionType(Lorg/bukkit/potion/PotionType;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/Arrow.getPotionContents()Lnet/minecraft/world/item/alchemy/PotionContents;` — 없음
  - `net/minecraft/world/item/alchemy/PotionContents.withPotion(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/item/alchemy/PotionContents;` — 클래스 없음
  - `net/minecraft/world/entity/projectile/Arrow.setPotionContents(Lnet/minecraft/world/item/alchemy/PotionContents;)V` — 없음
  - `net/minecraft/world/item/alchemy/PotionContents.customColor()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/item/alchemy/PotionContents.customEffects()Ljava/util/List;` — 클래스 없음
  - `net/minecraft/world/item/alchemy/PotionContents.<init>(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/List;)V` — 클래스 없음

```
0: aload_1
1: ifnull        28
4: aload_0
5: invokevirtual #58                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/Arrow;
8: aload_0
9: invokevirtual #58                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/Arrow;
12: invokevirtual #78                 // Method net/minecraft/world/entity/projectile/Arrow.getPotionContents:()Lnet/minecraft/world/item/alchemy/PotionContents;
15: aload_1
16: invokestatic  #223                // Method org/bukkit/craftbukkit/potion/CraftPotionType.bukkitToMinecraftHolder:(Lorg/bukkit/potion/PotionType;)Lnet/minecraft/core/Holder;
19: invokevirtual #227                // Method net/minecraft/world/item/alchemy/PotionContents.withPotion:(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/item/alchemy/PotionContents;
22: invokevirtual #100                // Method net/minecraft/world/entity/projectile/Arrow.setPotionContents:(Lnet/minecraft/world/item/alchemy/PotionContents;)V
25: goto          61
28: aload_0
29: invokevirtual #58                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/Arrow;
32: invokevirtual #78                 // Method net/minecraft/world/entity/projectile/Arrow.getPotionContents:()Lnet/minecraft/world/item/alchemy/PotionContents;
35: astore_2
36: aload_0
37: invokevirtual #58                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/Arrow;
40: new           #80                 // class net/minecraft/world/item/alchemy/PotionContents
43: dup
44: invokestatic  #232                // Method java/util/Optional.empty:()Ljava/util/Optional;
47: aload_2
48: invokevirtual #87                 // Method net/minecraft/world/item/alchemy/PotionContents.customColor:()Ljava/util/Optional;
51: aload_2
52: invokevirtual #111                // Method net/minecraft/world/item/alchemy/PotionContents.customEffects:()Ljava/util/List;
55: invokespecial #96                 // Method net/minecraft/world/item/alchemy/PotionContents."<init>":(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/List;)V
58: invokevirtual #100                // Method net/minecraft/world/entity/projectile/Arrow.setPotionContents:(Lnet/minecraft/world/item/alchemy/PotionContents;)V
61: return
```

## setColor(Lorg/bukkit/Color;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/Arrow.getPotionContents()Lnet/minecraft/world/item/alchemy/PotionContents;` — 없음
  - `net/minecraft/world/item/alchemy/PotionContents.potion()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/item/alchemy/PotionContents.customEffects()Ljava/util/List;` — 클래스 없음
  - `net/minecraft/world/item/alchemy/PotionContents.<init>(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/List;)V` — 클래스 없음
  - `net/minecraft/world/entity/projectile/Arrow.setPotionContents(Lnet/minecraft/world/item/alchemy/PotionContents;)V` — 없음

```
0: aload_1
1: ifnonnull     8
4: iconst_m1
5: goto          12
8: aload_1
9: invokevirtual #263                // Method org/bukkit/Color.asARGB:()I
12: istore_2
13: aload_0
14: invokevirtual #58                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/Arrow;
17: invokevirtual #78                 // Method net/minecraft/world/entity/projectile/Arrow.getPotionContents:()Lnet/minecraft/world/item/alchemy/PotionContents;
20: astore_3
21: aload_0
22: invokevirtual #58                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/Arrow;
25: new           #80                 // class net/minecraft/world/item/alchemy/PotionContents
28: dup
29: aload_3
30: invokevirtual #84                 // Method net/minecraft/world/item/alchemy/PotionContents.potion:()Ljava/util/Optional;
33: iload_2
34: invokestatic  #269                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
37: invokestatic  #272                // Method java/util/Optional.of:(Ljava/lang/Object;)Ljava/util/Optional;
40: aload_3
41: invokevirtual #111                // Method net/minecraft/world/item/alchemy/PotionContents.customEffects:()Ljava/util/List;
44: invokespecial #96                 // Method net/minecraft/world/item/alchemy/PotionContents."<init>":(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/List;)V
47: invokevirtual #100                // Method net/minecraft/world/entity/projectile/Arrow.setPotionContents:(Lnet/minecraft/world/item/alchemy/PotionContents;)V
50: return
```

