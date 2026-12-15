# org.bukkit.entity.MushroomCow

빠진 추상 멤버 11개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## addEffectToNextStew(Lio/papermc/paper/potion/SuspiciousEffectEntry;Z)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMushroomCow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMushroomCow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/component/SuspiciousStewEffects$Entry.<init>(Lnet/minecraft/core/Holder;I)V` — 클래스 없음
  - `net/minecraft/world/item/component/SuspiciousStewEffects.withEffectAdded(Lnet/minecraft/world/item/component/SuspiciousStewEffects$Entry;)Lnet/minecraft/world/item/component/SuspiciousStewEffects;` — 클래스 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #132                // String SuspiciousEffectEntry cannot be null
11: invokestatic  #107                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_1
15: invokeinterface #135,  1          // InterfaceMethod io/papermc/paper/potion/SuspiciousEffectEntry.effect:()Lorg/bukkit/potion/PotionEffectType;
20: invokestatic  #141                // Method org/bukkit/craftbukkit/potion/CraftPotionEffectType.bukkitToMinecraftHolder:(Lorg/bukkit/potion/PotionEffectType;)Lnet/minecraft/core/Holder;
23: astore_3
24: iload_2
25: ifne          43
28: aload_0
29: aload_1
30: invokeinterface #135,  1          // InterfaceMethod io/papermc/paper/potion/SuspiciousEffectEntry.effect:()Lorg/bukkit/potion/PotionEffectType;
35: invokevirtual #145                // Method hasEffectForNextStew:(Lorg/bukkit/potion/PotionEffectType;)Z
38: ifeq          43
41: iconst_0
42: ireturn
43: aload_0
44: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/animal/MushroomCow;
47: getfield      #48                 // Field net/minecraft/world/entity/animal/MushroomCow.stewEffects:Lnet/minecraft/world/item/component/SuspiciousStewEffects;
50: astore        4
52: aload         4
54: ifnonnull     62
57: getstatic     #150                // Field net/minecraft/world/item/component/SuspiciousStewEffects.EMPTY:Lnet/minecraft/world/item/component/SuspiciousStewEffects;
60: astore        4
62: new           #11                 // class net/minecraft/world/item/component/SuspiciousStewEffects$Entry
65: dup
66: aload_3
67: aload_1
68: invokeinterface #153,  1          // InterfaceMethod io/papermc/paper/potion/SuspiciousEffectEntry.duration:()I
73: invokespecial #156                // Method net/minecraft/world/item/component/SuspiciousStewEffects$Entry."<init>":(Lnet/minecraft/core/Holder;I)V
76: astore        5
78: aload_0
79: aload_1
80: invokeinterface #135,  1          // InterfaceMethod io/papermc/paper/potion/SuspiciousEffectEntry.effect:()Lorg/bukkit/potion/PotionEffectType;
85: invokevirtual #159                // Method removeEffectFromNextStew:(Lorg/bukkit/potion/PotionEffectType;)Z
88: pop
89: aload_0
90: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/animal/MushroomCow;
93: aload         4
95: aload         5
97: invokevirtual #163                // Method net/minecraft/world/item/component/SuspiciousStewEffects.withEffectAdded:(Lnet/minecraft/world/item/component/SuspiciousStewEffects$Entry;)Lnet/minecraft/world/item/component/SuspiciousStewEffects;
100: putfield      #48                 // Field net/minecraft/world/entity/animal/MushroomCow.stewEffects:Lnet/minecraft/world/item/component/SuspiciousStewEffects;
103: iconst_1
104: ireturn
```

## addEffectToNextStew(Lorg/bukkit/potion/PotionEffect;Z)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMushroomCow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMushroomCow.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #101                // String PotionEffect cannot be null
11: invokestatic  #107                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: aload_1
16: invokevirtual #113                // Method org/bukkit/potion/PotionEffect.getType:()Lorg/bukkit/potion/PotionEffectType;
19: aload_1
20: invokevirtual #117                // Method org/bukkit/potion/PotionEffect.getDuration:()I
23: invokestatic  #123                // InterfaceMethod io/papermc/paper/potion/SuspiciousEffectEntry.create:(Lorg/bukkit/potion/PotionEffectType;I)Lio/papermc/paper/potion/SuspiciousEffectEntry;
26: iload_2
27: invokevirtual #126                // Method addEffectToNextStew:(Lio/papermc/paper/potion/SuspiciousEffectEntry;Z)Z
30: ireturn
```

## clearEffectsForNextStew()V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMushroomCow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMushroomCow.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/animal/MushroomCow;
4: aconst_null
5: putfield      #48                 // Field net/minecraft/world/entity/animal/MushroomCow.stewEffects:Lnet/minecraft/world/item/component/SuspiciousStewEffects;
8: return
```

## getEffectsForNextStew()Ljava/util/List;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMushroomCow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMushroomCow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/component/SuspiciousStewEffects.effects()Ljava/util/List;` — 클래스 없음

```
0: aload_0
1: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/animal/MushroomCow;
4: getfield      #48                 // Field net/minecraft/world/entity/animal/MushroomCow.stewEffects:Lnet/minecraft/world/item/component/SuspiciousStewEffects;
7: astore_1
8: aload_1
9: ifnull        37
12: aload_1
13: invokevirtual #52                 // Method net/minecraft/world/item/component/SuspiciousStewEffects.effects:()Ljava/util/List;
16: invokeinterface #63,  1           // InterfaceMethod java/util/List.stream:()Ljava/util/stream/Stream;
21: invokedynamic #82,  0             // InvokeDynamic #0:apply:()Ljava/util/function/Function;
26: invokeinterface #88,  2           // InterfaceMethod java/util/stream/Stream.map:(Ljava/util/function/Function;)Ljava/util/stream/Stream;
31: invokeinterface #91,  1           // InterfaceMethod java/util/stream/Stream.toList:()Ljava/util/List;
36: areturn
37: invokestatic  #97                 // Method com/google/common/collect/ImmutableList.of:()Lcom/google/common/collect/ImmutableList;
40: areturn
```

## getStewEffects()Ljava/util/List;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMushroomCow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMushroomCow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/component/SuspiciousStewEffects.effects()Ljava/util/List;` — 클래스 없음
  - `net/minecraft/world/item/component/SuspiciousStewEffects$Entry.effect()Lnet/minecraft/core/Holder;` — 클래스 없음
  - `net/minecraft/world/item/component/SuspiciousStewEffects$Entry.duration()I` — 클래스 없음

```
0: aload_0
1: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/animal/MushroomCow;
4: getfield      #48                 // Field net/minecraft/world/entity/animal/MushroomCow.stewEffects:Lnet/minecraft/world/item/component/SuspiciousStewEffects;
7: ifnonnull     14
10: invokestatic  #240                // InterfaceMethod java/util/List.of:()Ljava/util/List;
13: areturn
14: new           #242                // class java/util/ArrayList
17: dup
18: aload_0
19: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/animal/MushroomCow;
22: getfield      #48                 // Field net/minecraft/world/entity/animal/MushroomCow.stewEffects:Lnet/minecraft/world/item/component/SuspiciousStewEffects;
25: invokevirtual #52                 // Method net/minecraft/world/item/component/SuspiciousStewEffects.effects:()Ljava/util/List;
28: invokeinterface #245,  1          // InterfaceMethod java/util/List.size:()I
33: invokespecial #248                // Method java/util/ArrayList."<init>":(I)V
36: astore_1
37: aload_0
38: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/animal/MushroomCow;
41: getfield      #48                 // Field net/minecraft/world/entity/animal/MushroomCow.stewEffects:Lnet/minecraft/world/item/component/SuspiciousStewEffects;
44: invokevirtual #52                 // Method net/minecraft/world/item/component/SuspiciousStewEffects.effects:()Ljava/util/List;
47: invokeinterface #252,  1          // InterfaceMethod java/util/List.iterator:()Ljava/util/Iterator;
52: astore_2
53: aload_2
54: invokeinterface #257,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
59: ifeq          96
62: aload_2
63: invokeinterface #261,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
68: checkcast     #11                 // class net/minecraft/world/item/component/SuspiciousStewEffects$Entry
71: astore_3
72: aload_1
73: aload_3
74: invokevirtual #264                // Method net/minecraft/world/item/component/SuspiciousStewEffects$Entry.effect:()Lnet/minecraft/core/Holder;
77: invokestatic  #268                // Method org/bukkit/craftbukkit/potion/CraftPotionEffectType.minecraftHolderToBukkit:(Lnet/minecraft/core/Holder;)Lorg/bukkit/potion/PotionEffectType;
80: aload_3
81: invokevirtual #269                // Method net/minecraft/world/item/component/SuspiciousStewEffects$Entry.duration:()I
84: invokestatic  #123                // InterfaceMethod io/papermc/paper/potion/SuspiciousEffectEntry.create:(Lorg/bukkit/potion/PotionEffectType;I)Lio/papermc/paper/potion/SuspiciousEffectEntry;
87: invokeinterface #272,  2          // InterfaceMethod java/util/List.add:(Ljava/lang/Object;)Z
92: pop
93: goto          53
96: aload_1
97: invokestatic  #278                // Method java/util/Collections.unmodifiableList:(Ljava/util/List;)Ljava/util/List;
100: areturn
```

## getVariant()Lorg/bukkit/entity/MushroomCow$Variant;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMushroomCow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMushroomCow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/MushroomCow.getVariant()Lnet/minecraft/world/entity/animal/MushroomCow$MushroomType;` — 없음
  - `net/minecraft/world/entity/animal/MushroomCow$MushroomType.ordinal()I` — 클래스 없음

```
0: invokestatic  #217                // Method org/bukkit/entity/MushroomCow$Variant.values:()[Lorg/bukkit/entity/MushroomCow$Variant;
3: aload_0
4: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/animal/MushroomCow;
7: invokevirtual #220                // Method net/minecraft/world/entity/animal/MushroomCow.getVariant:()Lnet/minecraft/world/entity/animal/MushroomCow$MushroomType;
10: invokevirtual #223                // Method net/minecraft/world/entity/animal/MushroomCow$MushroomType.ordinal:()I
13: aaload
14: areturn
```

## hasEffectForNextStew(Lorg/bukkit/potion/PotionEffectType;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMushroomCow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMushroomCow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/component/SuspiciousStewEffects.effects()Ljava/util/List;` — 클래스 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #172                // String potionEffectType cannot be null
11: invokestatic  #107                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/animal/MushroomCow;
18: getfield      #48                 // Field net/minecraft/world/entity/animal/MushroomCow.stewEffects:Lnet/minecraft/world/item/component/SuspiciousStewEffects;
21: astore_2
22: aload_2
23: ifnonnull     28
26: iconst_0
27: ireturn
28: aload_1
29: invokestatic  #141                // Method org/bukkit/craftbukkit/potion/CraftPotionEffectType.bukkitToMinecraftHolder:(Lorg/bukkit/potion/PotionEffectType;)Lnet/minecraft/core/Holder;
32: astore_3
33: aload_2
34: invokevirtual #52                 // Method net/minecraft/world/item/component/SuspiciousStewEffects.effects:()Ljava/util/List;
37: invokeinterface #63,  1           // InterfaceMethod java/util/List.stream:()Ljava/util/stream/Stream;
42: aload_3
43: invokedynamic #200,  0            // InvokeDynamic #2:test:(Lnet/minecraft/core/Holder;)Ljava/util/function/Predicate;
48: invokeinterface #204,  2          // InterfaceMethod java/util/stream/Stream.anyMatch:(Ljava/util/function/Predicate;)Z
53: ireturn
```

## hasEffectsForNextStew()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMushroomCow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMushroomCow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/component/SuspiciousStewEffects.effects()Ljava/util/List;` — 클래스 없음

```
0: aload_0
1: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/animal/MushroomCow;
4: getfield      #48                 // Field net/minecraft/world/entity/animal/MushroomCow.stewEffects:Lnet/minecraft/world/item/component/SuspiciousStewEffects;
7: astore_1
8: aload_1
9: ifnull        28
12: aload_1
13: invokevirtual #52                 // Method net/minecraft/world/item/component/SuspiciousStewEffects.effects:()Ljava/util/List;
16: invokeinterface #57,  1           // InterfaceMethod java/util/List.isEmpty:()Z
21: ifne          28
24: iconst_1
25: goto          29
28: iconst_0
29: ireturn
```

## removeEffectFromNextStew(Lorg/bukkit/potion/PotionEffectType;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMushroomCow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMushroomCow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/component/SuspiciousStewEffects.effects()Ljava/util/List;` — 클래스 없음
  - `net/minecraft/world/item/component/SuspiciousStewEffects.<init>(Ljava/util/List;)V` — 클래스 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #172                // String potionEffectType cannot be null
11: invokestatic  #107                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: aload_1
16: invokevirtual #145                // Method hasEffectForNextStew:(Lorg/bukkit/potion/PotionEffectType;)Z
19: ifne          24
22: iconst_0
23: ireturn
24: aload_0
25: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/animal/MushroomCow;
28: getfield      #48                 // Field net/minecraft/world/entity/animal/MushroomCow.stewEffects:Lnet/minecraft/world/item/component/SuspiciousStewEffects;
31: astore_2
32: aload_2
33: ifnonnull     38
36: iconst_0
37: ireturn
38: aload_1
39: invokestatic  #141                // Method org/bukkit/craftbukkit/potion/CraftPotionEffectType.bukkitToMinecraftHolder:(Lorg/bukkit/potion/PotionEffectType;)Lnet/minecraft/core/Holder;
42: astore_3
43: aload_0
44: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/animal/MushroomCow;
47: new           #13                 // class net/minecraft/world/item/component/SuspiciousStewEffects
50: dup
51: aload_2
52: invokevirtual #52                 // Method net/minecraft/world/item/component/SuspiciousStewEffects.effects:()Ljava/util/List;
55: invokeinterface #63,  1           // InterfaceMethod java/util/List.stream:()Ljava/util/stream/Stream;
60: aload_3
61: invokedynamic #185,  0            // InvokeDynamic #1:test:(Lnet/minecraft/core/Holder;)Ljava/util/function/Predicate;
66: invokeinterface #189,  2          // InterfaceMethod java/util/stream/Stream.filter:(Ljava/util/function/Predicate;)Ljava/util/stream/Stream;
71: invokeinterface #91,  1           // InterfaceMethod java/util/stream/Stream.toList:()Ljava/util/List;
76: invokespecial #192                // Method net/minecraft/world/item/component/SuspiciousStewEffects."<init>":(Ljava/util/List;)V
79: putfield      #48                 // Field net/minecraft/world/entity/animal/MushroomCow.stewEffects:Lnet/minecraft/world/item/component/SuspiciousStewEffects;
82: iconst_1
83: ireturn
```

## setStewEffects(Ljava/util/List;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMushroomCow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMushroomCow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/component/SuspiciousStewEffects$Entry.<init>(Lnet/minecraft/core/Holder;I)V` — 클래스 없음
  - `net/minecraft/world/item/component/SuspiciousStewEffects.<init>(Ljava/util/List;)V` — 클래스 없음

```
0: aload_1
1: invokeinterface #57,  1           // InterfaceMethod java/util/List.isEmpty:()Z
6: ifeq          18
9: aload_0
10: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/animal/MushroomCow;
13: aconst_null
14: putfield      #48                 // Field net/minecraft/world/entity/animal/MushroomCow.stewEffects:Lnet/minecraft/world/item/component/SuspiciousStewEffects;
17: return
18: new           #242                // class java/util/ArrayList
21: dup
22: aload_1
23: invokeinterface #245,  1          // InterfaceMethod java/util/List.size:()I
28: invokespecial #248                // Method java/util/ArrayList."<init>":(I)V
31: astore_2
32: aload_1
33: invokeinterface #252,  1          // InterfaceMethod java/util/List.iterator:()Ljava/util/Iterator;
38: astore_3
39: aload_3
40: invokeinterface #257,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
45: ifeq          93
48: aload_3
49: invokeinterface #261,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
54: checkcast     #119                // class io/papermc/paper/potion/SuspiciousEffectEntry
57: astore        4
59: aload_2
60: new           #11                 // class net/minecraft/world/item/component/SuspiciousStewEffects$Entry
63: dup
64: aload         4
66: invokeinterface #135,  1          // InterfaceMethod io/papermc/paper/potion/SuspiciousEffectEntry.effect:()Lorg/bukkit/potion/PotionEffectType;
71: invokestatic  #141                // Method org/bukkit/craftbukkit/potion/CraftPotionEffectType.bukkitToMinecraftHolder:(Lorg/bukkit/potion/PotionEffectType;)Lnet/minecraft/core/Holder;
74: aload         4
76: invokeinterface #153,  1          // InterfaceMethod io/papermc/paper/potion/SuspiciousEffectEntry.duration:()I
81: invokespecial #156                // Method net/minecraft/world/item/component/SuspiciousStewEffects$Entry."<init>":(Lnet/minecraft/core/Holder;I)V
84: invokeinterface #272,  2          // InterfaceMethod java/util/List.add:(Ljava/lang/Object;)Z
89: pop
90: goto          39
93: aload_0
94: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/animal/MushroomCow;
97: new           #13                 // class net/minecraft/world/item/component/SuspiciousStewEffects
100: dup
101: aload_2
102: invokespecial #192                // Method net/minecraft/world/item/component/SuspiciousStewEffects."<init>":(Ljava/util/List;)V
105: putfield      #48                 // Field net/minecraft/world/entity/animal/MushroomCow.stewEffects:Lnet/minecraft/world/item/component/SuspiciousStewEffects;
108: return
```

## setVariant(Lorg/bukkit/entity/MushroomCow$Variant;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMushroomCow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMushroomCow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/MushroomCow$MushroomType.values()[Lnet/minecraft/world/entity/animal/MushroomCow$MushroomType;` — 클래스 없음
  - `net/minecraft/world/entity/animal/MushroomCow.setVariant(Lnet/minecraft/world/entity/animal/MushroomCow$MushroomType;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #227                // String Variant cannot be null
11: invokestatic  #107                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/animal/MushroomCow;
18: invokestatic  #230                // Method net/minecraft/world/entity/animal/MushroomCow$MushroomType.values:()[Lnet/minecraft/world/entity/animal/MushroomCow$MushroomType;
21: aload_1
22: invokevirtual #231                // Method org/bukkit/entity/MushroomCow$Variant.ordinal:()I
25: aaload
26: invokevirtual #234                // Method net/minecraft/world/entity/animal/MushroomCow.setVariant:(Lnet/minecraft/world/entity/animal/MushroomCow$MushroomType;)V
29: return
```

