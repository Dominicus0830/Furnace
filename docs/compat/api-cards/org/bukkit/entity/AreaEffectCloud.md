# org.bukkit.entity.AreaEffectCloud

빠진 추상 멤버 19개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## addCustomEffect(Lorg/bukkit/potion/PotionEffect;Z)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAreaEffectCloud`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAreaEffectCloud.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/AreaEffectCloud.addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)V` — 없음

```
0: aload_0
1: aload_1
2: invokevirtual #187                // Method org/bukkit/potion/PotionEffect.getType:()Lorg/bukkit/potion/PotionEffectType;
5: invokevirtual #191                // Method hasCustomEffect:(Lorg/bukkit/potion/PotionEffectType;)Z
8: ifeq          26
11: iload_2
12: ifne          17
15: iconst_0
16: ireturn
17: aload_0
18: aload_1
19: invokevirtual #187                // Method org/bukkit/potion/PotionEffect.getType:()Lorg/bukkit/potion/PotionEffectType;
22: invokevirtual #194                // Method removeCustomEffect:(Lorg/bukkit/potion/PotionEffectType;)Z
25: pop
26: aload_0
27: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
30: aload_1
31: invokestatic  #200                // Method org/bukkit/craftbukkit/potion/CraftPotionUtil.fromBukkit:(Lorg/bukkit/potion/PotionEffect;)Lnet/minecraft/world/effect/MobEffectInstance;
34: invokevirtual #204                // Method net/minecraft/world/entity/AreaEffectCloud.addEffect:(Lnet/minecraft/world/effect/MobEffectInstance;)V
37: iconst_1
38: ireturn
```

## clearCustomEffects()V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAreaEffectCloud`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAreaEffectCloud.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/alchemy/PotionContents.potion()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/item/alchemy/PotionContents.customColor()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/item/alchemy/PotionContents.<init>(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/List;)V` — 클래스 없음
  - `net/minecraft/world/entity/AreaEffectCloud.setPotionContents(Lnet/minecraft/world/item/alchemy/PotionContents;)V` — 없음

```
0: aload_0
1: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
4: getfield      #134                // Field net/minecraft/world/entity/AreaEffectCloud.potionContents:Lnet/minecraft/world/item/alchemy/PotionContents;
7: astore_1
8: aload_0
9: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
12: new           #136                // class net/minecraft/world/item/alchemy/PotionContents
15: dup
16: aload_1
17: invokevirtual #151                // Method net/minecraft/world/item/alchemy/PotionContents.potion:()Ljava/util/Optional;
20: aload_1
21: invokevirtual #213                // Method net/minecraft/world/item/alchemy/PotionContents.customColor:()Ljava/util/Optional;
24: invokestatic  #217                // InterfaceMethod java/util/List.of:()Ljava/util/List;
27: invokespecial #173                // Method net/minecraft/world/item/alchemy/PotionContents."<init>":(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/List;)V
30: invokevirtual #177                // Method net/minecraft/world/entity/AreaEffectCloud.setPotionContents:(Lnet/minecraft/world/item/alchemy/PotionContents;)V
33: return
```

## getBasePotionData()Lorg/bukkit/potion/PotionData;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAreaEffectCloud`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAreaEffectCloud.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #326                // Method getBasePotionType:()Lorg/bukkit/potion/PotionType;
4: invokestatic  #329                // Method org/bukkit/craftbukkit/potion/CraftPotionUtil.toBukkit:(Lorg/bukkit/potion/PotionType;)Lorg/bukkit/potion/PotionData;
7: areturn
```

## getBasePotionType()Lorg/bukkit/potion/PotionType;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAreaEffectCloud`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAreaEffectCloud.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/alchemy/PotionContents.potion()Ljava/util/Optional;` — 클래스 없음

```
0: aload_0
1: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
4: getfield      #134                // Field net/minecraft/world/entity/AreaEffectCloud.potionContents:Lnet/minecraft/world/item/alchemy/PotionContents;
7: invokevirtual #151                // Method net/minecraft/world/item/alchemy/PotionContents.potion:()Ljava/util/Optional;
10: invokedynamic #355,  0            // InvokeDynamic #1:apply:()Ljava/util/function/Function;
15: invokevirtual #359                // Method java/util/Optional.map:(Ljava/util/function/Function;)Ljava/util/Optional;
18: aconst_null
19: invokevirtual #362                // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
22: checkcast     #364                // class org/bukkit/potion/PotionType
25: areturn
```

## getColor()Lorg/bukkit/Color;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAreaEffectCloud`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAreaEffectCloud.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/alchemy/PotionContents.getColor()I` — 클래스 없음

```
0: aload_0
1: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
4: getfield      #134                // Field net/minecraft/world/entity/AreaEffectCloud.potionContents:Lnet/minecraft/world/item/alchemy/PotionContents;
7: invokevirtual #138                // Method net/minecraft/world/item/alchemy/PotionContents.getColor:()I
10: ldc           #139                // int 16777215
12: iand
13: invokestatic  #145                // Method org/bukkit/Color.fromRGB:(I)Lorg/bukkit/Color;
16: areturn
```

## getCustomEffects()Ljava/util/List;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAreaEffectCloud`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAreaEffectCloud.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/alchemy/PotionContents.customEffects()Ljava/util/List;` — 클래스 없음

```
0: invokestatic  #223                // Method com/google/common/collect/ImmutableList.builder:()Lcom/google/common/collect/ImmutableList$Builder;
3: astore_1
4: aload_0
5: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
8: getfield      #134                // Field net/minecraft/world/entity/AreaEffectCloud.potionContents:Lnet/minecraft/world/item/alchemy/PotionContents;
11: invokevirtual #170                // Method net/minecraft/world/item/alchemy/PotionContents.customEffects:()Ljava/util/List;
14: invokeinterface #227,  1          // InterfaceMethod java/util/List.iterator:()Ljava/util/Iterator;
19: astore_2
20: aload_2
21: invokeinterface #233,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
26: ifeq          51
29: aload_2
30: invokeinterface #237,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
35: checkcast     #239                // class net/minecraft/world/effect/MobEffectInstance
38: astore_3
39: aload_1
40: aload_3
41: invokestatic  #243                // Method org/bukkit/craftbukkit/potion/CraftPotionUtil.toBukkit:(Lnet/minecraft/world/effect/MobEffectInstance;)Lorg/bukkit/potion/PotionEffect;
44: invokevirtual #247                // Method com/google/common/collect/ImmutableList$Builder.add:(Ljava/lang/Object;)Lcom/google/common/collect/ImmutableList$Builder;
47: pop
48: goto          20
51: aload_1
52: invokevirtual #251                // Method com/google/common/collect/ImmutableList$Builder.build:()Lcom/google/common/collect/ImmutableList;
55: areturn
```

## getOwnerUniqueId()Ljava/util/UUID;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAreaEffectCloud`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAreaEffectCloud.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
4: getfield      #402                // Field net/minecraft/world/entity/AreaEffectCloud.ownerUUID:Ljava/util/UUID;
7: areturn
```

## getParticle()Lorg/bukkit/Particle;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAreaEffectCloud`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAreaEffectCloud.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/AreaEffectCloud.getParticle()Lnet/minecraft/core/particles/ParticleOptions;` — 없음
  - `net/minecraft/core/particles/ParticleOptions.getType()Lnet/minecraft/core/particles/ParticleType;` — 구현

```
0: aload_0
1: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
4: invokevirtual #98                 // Method net/minecraft/world/entity/AreaEffectCloud.getParticle:()Lnet/minecraft/core/particles/ParticleOptions;
7: invokeinterface #104,  1          // InterfaceMethod net/minecraft/core/particles/ParticleOptions.getType:()Lnet/minecraft/core/particles/ParticleType;
12: invokestatic  #110                // Method org/bukkit/craftbukkit/CraftParticle.minecraftToBukkit:(Lnet/minecraft/core/particles/ParticleType;)Lorg/bukkit/Particle;
15: areturn
```

## getSource()Lorg/bukkit/projectiles/ProjectileSource;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAreaEffectCloud`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAreaEffectCloud.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/AreaEffectCloud.getOwner()Lnet/minecraft/world/entity/LivingEntity;` — 없음
  - `net/minecraft/world/entity/LivingEntity.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 구현

```
0: aload_0
1: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
4: invokevirtual #370                // Method net/minecraft/world/entity/AreaEffectCloud.getOwner:()Lnet/minecraft/world/entity/LivingEntity;
7: astore_1
8: aload_1
9: ifnonnull     16
12: aconst_null
13: goto          23
16: aload_1
17: invokevirtual #376                // Method net/minecraft/world/entity/LivingEntity.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
20: checkcast     #378                // class org/bukkit/entity/LivingEntity
23: areturn
```

## hasCustomEffect(Lorg/bukkit/potion/PotionEffectType;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAreaEffectCloud`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAreaEffectCloud.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/alchemy/PotionContents.customEffects()Ljava/util/List;` — 클래스 없음
  - `net/minecraft/world/effect/MobEffectInstance.getEffect()Lnet/minecraft/core/Holder;` — 구현

```
0: aload_0
1: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
4: getfield      #134                // Field net/minecraft/world/entity/AreaEffectCloud.potionContents:Lnet/minecraft/world/item/alchemy/PotionContents;
7: invokevirtual #170                // Method net/minecraft/world/item/alchemy/PotionContents.customEffects:()Ljava/util/List;
10: invokeinterface #227,  1          // InterfaceMethod java/util/List.iterator:()Ljava/util/Iterator;
15: astore_2
16: aload_2
17: invokeinterface #233,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
22: ifeq          51
25: aload_2
26: invokeinterface #237,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
31: checkcast     #239                // class net/minecraft/world/effect/MobEffectInstance
34: astore_3
35: aload_3
36: invokevirtual #258                // Method net/minecraft/world/effect/MobEffectInstance.getEffect:()Lnet/minecraft/core/Holder;
39: aload_1
40: invokestatic  #262                // Method org/bukkit/craftbukkit/potion/CraftPotionUtil.equals:(Lnet/minecraft/core/Holder;Lorg/bukkit/potion/PotionEffectType;)Z
43: ifeq          48
46: iconst_1
47: ireturn
48: goto          16
51: iconst_0
52: ireturn
```

## hasCustomEffects()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAreaEffectCloud`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAreaEffectCloud.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/alchemy/PotionContents.customEffects()Ljava/util/List;` — 클래스 없음

```
0: aload_0
1: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
4: getfield      #134                // Field net/minecraft/world/entity/AreaEffectCloud.potionContents:Lnet/minecraft/world/item/alchemy/PotionContents;
7: invokevirtual #170                // Method net/minecraft/world/item/alchemy/PotionContents.customEffects:()Ljava/util/List;
10: invokeinterface #268,  1          // InterfaceMethod java/util/List.isEmpty:()Z
15: ifne          22
18: iconst_1
19: goto          23
22: iconst_0
23: ireturn
```

## removeCustomEffect(Lorg/bukkit/potion/PotionEffectType;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAreaEffectCloud`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAreaEffectCloud.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/alchemy/PotionContents.potion()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/item/alchemy/PotionContents.customColor()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/item/alchemy/PotionContents.customEffects()Ljava/util/List;` — 클래스 없음
  - `net/minecraft/world/item/alchemy/PotionContents.<init>(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/List;)V` — 클래스 없음
  - `net/minecraft/world/entity/AreaEffectCloud.setPotionContents(Lnet/minecraft/world/item/alchemy/PotionContents;)V` — 없음

```
0: aload_0
1: aload_1
2: invokevirtual #191                // Method hasCustomEffect:(Lorg/bukkit/potion/PotionEffectType;)Z
5: ifne          10
8: iconst_0
9: ireturn
10: aload_1
11: invokestatic  #274                // Method org/bukkit/craftbukkit/potion/CraftPotionEffectType.bukkitToMinecraftHolder:(Lorg/bukkit/potion/PotionEffectType;)Lnet/minecraft/core/Holder;
14: astore_2
15: aload_0
16: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
19: getfield      #134                // Field net/minecraft/world/entity/AreaEffectCloud.potionContents:Lnet/minecraft/world/item/alchemy/PotionContents;
22: astore_3
23: aload_0
24: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
27: new           #136                // class net/minecraft/world/item/alchemy/PotionContents
30: dup
31: aload_3
32: invokevirtual #151                // Method net/minecraft/world/item/alchemy/PotionContents.potion:()Ljava/util/Optional;
35: aload_3
36: invokevirtual #213                // Method net/minecraft/world/item/alchemy/PotionContents.customColor:()Ljava/util/Optional;
39: aload_3
40: invokevirtual #170                // Method net/minecraft/world/item/alchemy/PotionContents.customEffects:()Ljava/util/List;
43: invokeinterface #278,  1          // InterfaceMethod java/util/List.stream:()Ljava/util/stream/Stream;
48: aload_2
49: invokedynamic #298,  0            // InvokeDynamic #0:test:(Lnet/minecraft/core/Holder;)Ljava/util/function/Predicate;
54: invokeinterface #304,  2          // InterfaceMethod java/util/stream/Stream.filter:(Ljava/util/function/Predicate;)Ljava/util/stream/Stream;
59: invokeinterface #307,  1          // InterfaceMethod java/util/stream/Stream.toList:()Ljava/util/List;
64: invokespecial #173                // Method net/minecraft/world/item/alchemy/PotionContents."<init>":(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/List;)V
67: invokevirtual #177                // Method net/minecraft/world/entity/AreaEffectCloud.setPotionContents:(Lnet/minecraft/world/item/alchemy/PotionContents;)V
70: iconst_1
71: ireturn
```

## setBasePotionData(Lorg/bukkit/potion/PotionData;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAreaEffectCloud`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAreaEffectCloud.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: invokestatic  #315                // Method org/bukkit/craftbukkit/potion/CraftPotionUtil.fromBukkit:(Lorg/bukkit/potion/PotionData;)Lorg/bukkit/potion/PotionType;
5: invokevirtual #319                // Method setBasePotionType:(Lorg/bukkit/potion/PotionType;)V
8: return
```

## setBasePotionType(Lorg/bukkit/potion/PotionType;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAreaEffectCloud`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAreaEffectCloud.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/alchemy/PotionContents.withPotion(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/item/alchemy/PotionContents;` — 클래스 없음
  - `net/minecraft/world/entity/AreaEffectCloud.setPotionContents(Lnet/minecraft/world/item/alchemy/PotionContents;)V` — 없음
  - `net/minecraft/world/item/alchemy/PotionContents.customColor()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/item/alchemy/PotionContents.customEffects()Ljava/util/List;` — 클래스 없음
  - `net/minecraft/world/item/alchemy/PotionContents.<init>(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/List;)V` — 클래스 없음

```
0: aload_1
1: ifnull        28
4: aload_0
5: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
8: aload_0
9: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
12: getfield      #134                // Field net/minecraft/world/entity/AreaEffectCloud.potionContents:Lnet/minecraft/world/item/alchemy/PotionContents;
15: aload_1
16: invokestatic  #334                // Method org/bukkit/craftbukkit/potion/CraftPotionType.bukkitToMinecraftHolder:(Lorg/bukkit/potion/PotionType;)Lnet/minecraft/core/Holder;
19: invokevirtual #338                // Method net/minecraft/world/item/alchemy/PotionContents.withPotion:(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/item/alchemy/PotionContents;
22: invokevirtual #177                // Method net/minecraft/world/entity/AreaEffectCloud.setPotionContents:(Lnet/minecraft/world/item/alchemy/PotionContents;)V
25: goto          61
28: aload_0
29: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
32: getfield      #134                // Field net/minecraft/world/entity/AreaEffectCloud.potionContents:Lnet/minecraft/world/item/alchemy/PotionContents;
35: astore_2
36: aload_0
37: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
40: new           #136                // class net/minecraft/world/item/alchemy/PotionContents
43: dup
44: invokestatic  #341                // Method java/util/Optional.empty:()Ljava/util/Optional;
47: aload_2
48: invokevirtual #213                // Method net/minecraft/world/item/alchemy/PotionContents.customColor:()Ljava/util/Optional;
51: aload_2
52: invokevirtual #170                // Method net/minecraft/world/item/alchemy/PotionContents.customEffects:()Ljava/util/List;
55: invokespecial #173                // Method net/minecraft/world/item/alchemy/PotionContents."<init>":(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/List;)V
58: invokevirtual #177                // Method net/minecraft/world/entity/AreaEffectCloud.setPotionContents:(Lnet/minecraft/world/item/alchemy/PotionContents;)V
61: return
```

## setColor(Lorg/bukkit/Color;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAreaEffectCloud`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAreaEffectCloud.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/alchemy/PotionContents.potion()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/item/alchemy/PotionContents.customEffects()Ljava/util/List;` — 클래스 없음
  - `net/minecraft/world/item/alchemy/PotionContents.<init>(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/List;)V` — 클래스 없음
  - `net/minecraft/world/entity/AreaEffectCloud.setPotionContents(Lnet/minecraft/world/item/alchemy/PotionContents;)V` — 없음

```
0: aload_0
1: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
4: getfield      #134                // Field net/minecraft/world/entity/AreaEffectCloud.potionContents:Lnet/minecraft/world/item/alchemy/PotionContents;
7: astore_2
8: aload_0
9: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
12: new           #136                // class net/minecraft/world/item/alchemy/PotionContents
15: dup
16: aload_2
17: invokevirtual #151                // Method net/minecraft/world/item/alchemy/PotionContents.potion:()Ljava/util/Optional;
20: aload_1
21: invokevirtual #154                // Method org/bukkit/Color.asRGB:()I
24: invokestatic  #160                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
27: invokestatic  #166                // Method java/util/Optional.of:(Ljava/lang/Object;)Ljava/util/Optional;
30: aload_2
31: invokevirtual #170                // Method net/minecraft/world/item/alchemy/PotionContents.customEffects:()Ljava/util/List;
34: invokespecial #173                // Method net/minecraft/world/item/alchemy/PotionContents."<init>":(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/List;)V
37: invokevirtual #177                // Method net/minecraft/world/entity/AreaEffectCloud.setPotionContents:(Lnet/minecraft/world/item/alchemy/PotionContents;)V
40: return
```

## setOwnerUniqueId(Ljava/util/UUID;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAreaEffectCloud`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAreaEffectCloud.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/AreaEffectCloud.setOwner(Lnet/minecraft/world/entity/LivingEntity;)V` — 없음

```
0: aload_0
1: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
4: aconst_null
5: invokevirtual #392                // Method net/minecraft/world/entity/AreaEffectCloud.setOwner:(Lnet/minecraft/world/entity/LivingEntity;)V
8: aload_0
9: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
12: aload_1
13: putfield      #402                // Field net/minecraft/world/entity/AreaEffectCloud.ownerUUID:Ljava/util/UUID;
16: return
```

## setParticle(Lorg/bukkit/Particle;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAreaEffectCloud`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAreaEffectCloud.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: aconst_null
3: invokevirtual #115                // Method setParticle:(Lorg/bukkit/Particle;Ljava/lang/Object;)V
6: return
```

## setParticle(Lorg/bukkit/Particle;Ljava/lang/Object;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAreaEffectCloud`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAreaEffectCloud.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/AreaEffectCloud.setParticle(Lnet/minecraft/core/particles/ParticleOptions;)V` — 없음

```
0: aload_0
1: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
4: aload_1
5: aload_2
6: invokestatic  #122                // Method org/bukkit/craftbukkit/CraftParticle.createParticleParam:(Lorg/bukkit/Particle;Ljava/lang/Object;)Lnet/minecraft/core/particles/ParticleOptions;
9: invokevirtual #125                // Method net/minecraft/world/entity/AreaEffectCloud.setParticle:(Lnet/minecraft/core/particles/ParticleOptions;)V
12: return
```

## setSource(Lorg/bukkit/projectiles/ProjectileSource;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAreaEffectCloud`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAreaEffectCloud.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/AreaEffectCloud.setOwner(Lnet/minecraft/world/entity/LivingEntity;)V` — 없음

```
0: aload_1
1: instanceof    #386                // class org/bukkit/craftbukkit/entity/CraftLivingEntity
4: ifeq          26
7: aload_1
8: checkcast     #386                // class org/bukkit/craftbukkit/entity/CraftLivingEntity
11: astore_2
12: aload_0
13: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
16: aload_2
17: invokevirtual #388                // Method org/bukkit/craftbukkit/entity/CraftLivingEntity.getHandle:()Lnet/minecraft/world/entity/LivingEntity;
20: invokevirtual #392                // Method net/minecraft/world/entity/AreaEffectCloud.setOwner:(Lnet/minecraft/world/entity/LivingEntity;)V
23: goto          34
26: aload_0
27: invokevirtual #43                 // Method getHandle:()Lnet/minecraft/world/entity/AreaEffectCloud;
30: aconst_null
31: invokevirtual #392                // Method net/minecraft/world/entity/AreaEffectCloud.setOwner:(Lnet/minecraft/world/entity/LivingEntity;)V
34: return
```

