# org.bukkit.UnsafeValues

빠진 추상 멤버 33개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## componentFlattener()Lnet/kyori/adventure/text/flattener/ComponentFlattener;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드: 없음

```
0: getstatic     #112                // Field io/papermc/paper/adventure/PaperAdventure.FLATTENER:Lnet/kyori/adventure/text/flattener/ComponentFlattener;
3: areturn
```

## computeTooltipLines(Lorg/bukkit/inventory/ItemStack;Lio/papermc/paper/inventory/tooltip/TooltipContext;Lorg/bukkit/entity/Player;)Ljava/util/List;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/TooltipFlag$Default.asCreative()Lnet/minecraft/world/item/TooltipFlag$Default;` — 클래스 없음
  - `net/minecraft/server/MinecraftServer.getServer()Lnet/minecraft/server/MinecraftServer;` — 구현
  - `net/minecraft/server/MinecraftServer.registryAccess()Lnet/minecraft/core/RegistryAccess$Frozen;` — 구현
  - `net/minecraft/server/level/ServerPlayer.level()Lnet/minecraft/world/level/Level;` — 없음
  - `net/minecraft/world/level/Level.registryAccess()Lnet/minecraft/core/RegistryAccess;` — 구현
  - `net/minecraft/world/item/Item$TooltipContext.of(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/Item$TooltipContext;` — 클래스 없음
  - `net/minecraft/world/item/ItemStack.getTooltipLines(Lnet/minecraft/world/item/Item$TooltipContext;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/TooltipFlag;)Ljava/util/List;` — 없음

```
0: aload_2
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1428               // String tooltipContext cannot be null
12: invokestatic  #301                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_2
16: invokeinterface #1433,  1         // InterfaceMethod io/papermc/paper/inventory/tooltip/TooltipContext.isAdvanced:()Z
21: ifeq          30
24: getstatic     #1437               // Field net/minecraft/world/item/TooltipFlag.ADVANCED:Lnet/minecraft/world/item/TooltipFlag$Default;
27: goto          33
30: getstatic     #1440               // Field net/minecraft/world/item/TooltipFlag.NORMAL:Lnet/minecraft/world/item/TooltipFlag$Default;
33: astore        4
35: aload_2
36: invokeinterface #1443,  1         // InterfaceMethod io/papermc/paper/inventory/tooltip/TooltipContext.isCreative:()Z
41: ifeq          51
44: aload         4
46: invokevirtual #1447               // Method net/minecraft/world/item/TooltipFlag$Default.asCreative:()Lnet/minecraft/world/item/TooltipFlag$Default;
49: astore        4
51: aload_1
52: invokestatic  #420                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
55: aload_3
56: ifnonnull     68
59: invokestatic  #498                // Method net/minecraft/server/MinecraftServer.getServer:()Lnet/minecraft/server/MinecraftServer;
62: invokevirtual #1052               // Method net/minecraft/server/MinecraftServer.registryAccess:()Lnet/minecraft/core/RegistryAccess$Frozen;
65: goto          81
68: aload_3
69: checkcast     #1449               // class org/bukkit/craftbukkit/entity/CraftPlayer
72: invokevirtual #1452               // Method org/bukkit/craftbukkit/entity/CraftPlayer.getHandle:()Lnet/minecraft/server/level/ServerPlayer;
75: invokevirtual #1458               // Method net/minecraft/server/level/ServerPlayer.level:()Lnet/minecraft/world/level/Level;
78: invokevirtual #1461               // Method net/minecraft/world/level/Level.registryAccess:()Lnet/minecraft/core/RegistryAccess;
81: invokestatic  #1466               // InterfaceMethod net/minecraft/world/item/Item$TooltipContext.of:(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/Item$TooltipContext;
84: aload_3
85: ifnonnull     92
88: aconst_null
89: goto          99
92: aload_3
93: checkcast     #1449               // class org/bukkit/craftbukkit/entity/CraftPlayer
96: invokevirtual #1452               // Method org/bukkit/craftbukkit/entity/CraftPlayer.getHandle:()Lnet/minecraft/server/level/ServerPlayer;
99: aload         4
101: invokevirtual #1472               // Method net/minecraft/world/item/ItemStack.getTooltipLines:(Lnet/minecraft/world/item/Item$TooltipContext;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/TooltipFlag;)Ljava/util/List;
104: astore        5
106: aload         5
108: invokeinterface #1476,  1         // InterfaceMethod java/util/List.stream:()Ljava/util/stream/Stream;
113: invokedynamic #1483,  0           // InvokeDynamic #15:apply:()Ljava/util/function/Function;
118: invokeinterface #1488,  2         // InterfaceMethod java/util/stream/Stream.map:(Ljava/util/function/Function;)Ljava/util/stream/Stream;
123: invokeinterface #1491,  1         // InterfaceMethod java/util/stream/Stream.toList:()Ljava/util/List;
128: areturn
```

## createDamageSourceBuilder(Lorg/bukkit/damage/DamageType;)Lorg/bukkit/damage/DamageSource$Builder;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드: 없음

```
0: new           #1012               // class org/bukkit/craftbukkit/damage/CraftDamageSourceBuilder
3: dup
4: aload_1
5: invokespecial #1015               // Method org/bukkit/craftbukkit/damage/CraftDamageSourceBuilder."<init>":(Lorg/bukkit/damage/DamageType;)V
8: areturn
```

## deserializeEntity([BLorg/bukkit/World;Z)Lorg/bukkit/entity/Entity;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/nbt/CompoundTag.getInt(Ljava/lang/String;)I` — 구현
  - `net/minecraft/nbt/CompoundTag.remove(Ljava/lang/String;)V` — 구현
  - `net/minecraft/world/entity/EntityType.create(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;` — 구현
  - `net/minecraft/world/entity/Entity.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 구현

```
0: aload_1
1: ldc_w         #1066               // String null cannot be deserialized
4: invokestatic  #1040               // Method com/google/common/base/Preconditions.checkNotNull:(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
7: pop
8: aload_1
9: arraylength
10: ifle          17
13: iconst_1
14: goto          18
17: iconst_0
18: ldc_w         #1068               // String cannot deserialize nothing
21: invokestatic  #301                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
24: aload_0
25: aload_1
26: invokevirtual #1072               // Method deserializeNbtFromBytes:([B)Lnet/minecraft/nbt/CompoundTag;
29: astore        4
31: aload         4
33: ldc_w         #1074               // String DataVersion
36: invokevirtual #1078               // Method net/minecraft/nbt/CompoundTag.getInt:(Ljava/lang/String;)I
39: istore        5
41: getstatic     #1199               // Field ca/spottedleaf/dataconverter/minecraft/datatypes/MCTypeRegistry.ENTITY:Lca/spottedleaf/dataconverter/minecraft/datatypes/IDDataType;
44: aload         4
46: iload         5
48: aload_0
49: invokevirtual #305                // Method getDataVersion:()I
52: invokestatic  #1090               // Method ca/spottedleaf/dataconverter/minecraft/MCDataConverter.convertTag:(Lca/spottedleaf/dataconverter/minecraft/datatypes/MCDataType;Lnet/minecraft/nbt/CompoundTag;II)Lnet/minecraft/nbt/CompoundTag;
55: astore        4
57: iload_3
58: ifne          69
61: aload         4
63: ldc_w         #1201               // String UUID
66: invokevirtual #1204               // Method net/minecraft/nbt/CompoundTag.remove:(Ljava/lang/String;)V
69: aload         4
71: aload_2
72: checkcast     #1206               // class org/bukkit/craftbukkit/CraftWorld
75: invokevirtual #1209               // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
78: invokestatic  #1213               // Method net/minecraft/world/entity/EntityType.create:(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;
81: invokedynamic #1223,  0           // InvokeDynamic #12:get:()Ljava/util/function/Supplier;
86: invokevirtual #1226               // Method java/util/Optional.orElseThrow:(Ljava/util/function/Supplier;)Ljava/lang/Object;
89: checkcast     #1190               // class net/minecraft/world/entity/Entity
92: invokevirtual #1230               // Method net/minecraft/world/entity/Entity.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
95: areturn
```

## deserializeItem([B)Lorg/bukkit/inventory/ItemStack;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/nbt/CompoundTag.getInt(Ljava/lang/String;)I` — 구현
  - `net/minecraft/server/MinecraftServer.getServer()Lnet/minecraft/server/MinecraftServer;` — 구현
  - `net/minecraft/server/MinecraftServer.registryAccess()Lnet/minecraft/core/RegistryAccess$Frozen;` — 구현
  - `net/minecraft/world/item/ItemStack.parse(Lnet/minecraft/core/HolderLookup$Provider;Lnet/minecraft/nbt/Tag;)Ljava/util/Optional;` — 없음

```
0: aload_1
1: ldc_w         #1066               // String null cannot be deserialized
4: invokestatic  #1040               // Method com/google/common/base/Preconditions.checkNotNull:(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
7: pop
8: aload_1
9: arraylength
10: ifle          17
13: iconst_1
14: goto          18
17: iconst_0
18: ldc_w         #1068               // String cannot deserialize nothing
21: invokestatic  #301                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
24: aload_0
25: aload_1
26: invokevirtual #1072               // Method deserializeNbtFromBytes:([B)Lnet/minecraft/nbt/CompoundTag;
29: astore_2
30: aload_2
31: ldc_w         #1074               // String DataVersion
34: invokevirtual #1078               // Method net/minecraft/nbt/CompoundTag.getInt:(Ljava/lang/String;)I
37: istore_3
38: getstatic     #1084               // Field ca/spottedleaf/dataconverter/minecraft/datatypes/MCTypeRegistry.ITEM_STACK:Lca/spottedleaf/dataconverter/minecraft/datatypes/IDDataType;
41: aload_2
42: iload_3
43: aload_0
44: invokevirtual #305                // Method getDataVersion:()I
47: invokestatic  #1090               // Method ca/spottedleaf/dataconverter/minecraft/MCDataConverter.convertTag:(Lca/spottedleaf/dataconverter/minecraft/datatypes/MCDataType;Lnet/minecraft/nbt/CompoundTag;II)Lnet/minecraft/nbt/CompoundTag;
50: astore_2
51: invokestatic  #498                // Method net/minecraft/server/MinecraftServer.getServer:()Lnet/minecraft/server/MinecraftServer;
54: invokevirtual #1052               // Method net/minecraft/server/MinecraftServer.registryAccess:()Lnet/minecraft/core/RegistryAccess$Frozen;
57: aload_2
58: invokestatic  #1093               // Method net/minecraft/world/item/ItemStack.parse:(Lnet/minecraft/core/HolderLookup$Provider;Lnet/minecraft/nbt/Tag;)Ljava/util/Optional;
61: invokevirtual #946                // Method java/util/Optional.orElseThrow:()Ljava/lang/Object;
64: checkcast     #450                // class net/minecraft/world/item/ItemStack
67: invokestatic  #1097               // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asCraftMirror:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/craftbukkit/inventory/CraftItemStack;
70: areturn
```

## fromLegacy(Lorg/bukkit/Material;)Lorg/bukkit/Material;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: invokestatic  #250                // Method org/bukkit/craftbukkit/legacy/CraftLegacy.fromLegacy:(Lorg/bukkit/Material;)Lorg/bukkit/Material;
4: areturn
```

## fromLegacy(Lorg/bukkit/Material;B)Lorg/bukkit/block/data/BlockData;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: iload_2
2: invokestatic  #171                // Method getBlock:(Lorg/bukkit/Material;B)Lnet/minecraft/world/level/block/state/BlockState;
5: invokestatic  #292                // Method org/bukkit/craftbukkit/block/data/CraftBlockData.fromData:(Lnet/minecraft/world/level/block/state/BlockState;)Lorg/bukkit/craftbukkit/block/data/CraftBlockData;
8: areturn
```

## fromLegacy(Lorg/bukkit/material/MaterialData;)Lorg/bukkit/Material;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: invokestatic  #281                // Method org/bukkit/craftbukkit/legacy/CraftLegacy.fromLegacy:(Lorg/bukkit/material/MaterialData;)Lorg/bukkit/Material;
4: areturn
```

## fromLegacy(Lorg/bukkit/material/MaterialData;Z)Lorg/bukkit/Material;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: iload_2
2: invokestatic  #284                // Method org/bukkit/craftbukkit/legacy/CraftLegacy.fromLegacy:(Lorg/bukkit/material/MaterialData;Z)Lorg/bukkit/Material;
5: areturn
```

## get(Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/String;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ldc_w         #1503               // class org/bukkit/enchantments/Enchantment
4: if_acmpne     15
7: getstatic     #814                // Field org/bukkit/craftbukkit/util/ApiVersion.CURRENT:Lorg/bukkit/craftbukkit/util/ApiVersion;
10: aload_2
11: invokestatic  #1509               // Method org/bukkit/craftbukkit/legacy/FieldRename.convertEnchantmentName:(Lorg/bukkit/craftbukkit/util/ApiVersion;Ljava/lang/String;)Ljava/lang/String;
14: areturn
15: aload_2
16: areturn
```

## get(Lorg/bukkit/Registry;Lorg/bukkit/NamespacedKey;)Lorg/bukkit/Keyed;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: aload_2
2: getstatic     #814                // Field org/bukkit/craftbukkit/util/ApiVersion.CURRENT:Lorg/bukkit/craftbukkit/util/ApiVersion;
5: invokestatic  #1518               // Method org/bukkit/craftbukkit/CraftRegistry.get:(Lorg/bukkit/Registry;Lorg/bukkit/NamespacedKey;Lorg/bukkit/craftbukkit/util/ApiVersion;)Lorg/bukkit/Keyed;
8: areturn
```

## getBiomeKey(Lorg/bukkit/RegionAccessor;III)Lorg/bukkit/NamespacedKey;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/WorldGenLevel.registryAccess()Lnet/minecraft/core/RegistryAccess;` — 없음
  - `net/minecraft/core/RegistryAccess.registryOrThrow(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/core/Registry;` — 구현
  - `net/minecraft/core/BlockPos.<init>(III)V` — 구현
  - `net/minecraft/world/level/WorldGenLevel.getBiome(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/Holder;` — 없음
  - `net/minecraft/core/Holder.value()Ljava/lang/Object;` — 구현
  - `net/minecraft/core/Registry.getKey(Ljava/lang/Object;)Lnet/minecraft/resources/ResourceLocation;` — 구현

```
0: aload_1
1: checkcast     #1340               // class org/bukkit/craftbukkit/CraftRegionAccessor
4: astore        5
6: aload         5
8: invokevirtual #1343               // Method org/bukkit/craftbukkit/CraftRegionAccessor.getHandle:()Lnet/minecraft/world/level/WorldGenLevel;
11: invokeinterface #1347,  1         // InterfaceMethod net/minecraft/world/level/WorldGenLevel.registryAccess:()Lnet/minecraft/core/RegistryAccess;
16: getstatic     #1350               // Field net/minecraft/core/registries/Registries.BIOME:Lnet/minecraft/resources/ResourceKey;
19: invokeinterface #1353,  2         // InterfaceMethod net/minecraft/core/RegistryAccess.registryOrThrow:(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/core/Registry;
24: aload         5
26: invokevirtual #1343               // Method org/bukkit/craftbukkit/CraftRegionAccessor.getHandle:()Lnet/minecraft/world/level/WorldGenLevel;
29: new           #1355               // class net/minecraft/core/BlockPos
32: dup
33: iload_2
34: iload_3
35: iload         4
37: invokespecial #1358               // Method net/minecraft/core/BlockPos."<init>":(III)V
40: invokeinterface #1362,  2         // InterfaceMethod net/minecraft/world/level/WorldGenLevel.getBiome:(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/Holder;
45: invokeinterface #1364,  1         // InterfaceMethod net/minecraft/core/Holder.value:()Ljava/lang/Object;
50: checkcast     #1366               // class net/minecraft/world/level/biome/Biome
53: invokeinterface #1369,  2         // InterfaceMethod net/minecraft/core/Registry.getKey:(Ljava/lang/Object;)Lnet/minecraft/resources/ResourceLocation;
58: invokestatic  #1373               // Method org/bukkit/craftbukkit/util/CraftNamespacedKey.fromMinecraft:(Lnet/minecraft/resources/ResourceLocation;)Lorg/bukkit/NamespacedKey;
61: areturn
```

## getCreativeCategory(Lorg/bukkit/Material;)Lorg/bukkit/inventory/CreativeCategory;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: invokevirtual #911                // Method org/bukkit/Material.getCreativeCategory:()Lorg/bukkit/inventory/CreativeCategory;
4: areturn
```

## getDamageEffect(Ljava/lang/String;)Lorg/bukkit/damage/DamageEffect;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1003               // String key cannot be null
12: invokestatic  #301                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: invokestatic  #1008               // Method org/bukkit/craftbukkit/damage/CraftDamageEffect.getById:(Ljava/lang/String;)Lorg/bukkit/damage/DamageEffect;
19: areturn
```

## getDefaultAttributeModifiers(Lorg/bukkit/Material;Lorg/bukkit/inventory/EquipmentSlot;)Lcom/google/common/collect/Multimap;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: invokevirtual #895                // Method org/bukkit/Material.asItemType:()Lorg/bukkit/inventory/ItemType;
4: astore_3
5: aload_3
6: ifnull        13
9: iconst_1
10: goto          14
13: iconst_0
14: aload_1
15: invokestatic  #724                // Method java/lang/String.valueOf:(Ljava/lang/Object;)Ljava/lang/String;
18: invokedynamic #900,  0            // InvokeDynamic #9:makeConcatWithConstants:(Ljava/lang/String;)Ljava/lang/String;
23: invokestatic  #301                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
26: aload_3
27: aload_2
28: invokeinterface #903,  2          // InterfaceMethod org/bukkit/inventory/ItemType.getDefaultAttributeModifiers:(Lorg/bukkit/inventory/EquipmentSlot;)Lcom/google/common/collect/Multimap;
33: areturn
```

## getDefaultEntityAttributes(Lorg/bukkit/NamespacedKey;)Lorg/bukkit/attribute/Attributable;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/core/DefaultedRegistry.get(Lnet/minecraft/resources/ResourceLocation;)Ljava/lang/Object;` — 없음
  - `net/minecraft/world/entity/ai/attributes/DefaultAttributes.getSupplier(Lnet/minecraft/world/entity/EntityType;)Lnet/minecraft/world/entity/ai/attributes/AttributeSupplier;` — 클래스 없음

```
0: aload_0
1: aload_1
2: invokevirtual #1322               // Method hasDefaultEntityAttributes:(Lorg/bukkit/NamespacedKey;)Z
5: aload_1
6: invokestatic  #724                // Method java/lang/String.valueOf:(Ljava/lang/Object;)Ljava/lang/String;
9: invokedynamic #1325,  0           // InvokeDynamic #13:makeConcatWithConstants:(Ljava/lang/String;)Ljava/lang/String;
14: invokestatic  #301                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
17: getstatic     #1306               // Field net/minecraft/core/registries/BuiltInRegistries.ENTITY_TYPE:Lnet/minecraft/core/DefaultedRegistry;
20: aload_1
21: invokestatic  #269                // Method org/bukkit/craftbukkit/util/CraftNamespacedKey.toMinecraft:(Lorg/bukkit/NamespacedKey;)Lnet/minecraft/resources/ResourceLocation;
24: invokeinterface #1311,  2         // InterfaceMethod net/minecraft/core/DefaultedRegistry.get:(Lnet/minecraft/resources/ResourceLocation;)Ljava/lang/Object;
29: checkcast     #927                // class net/minecraft/world/entity/EntityType
32: invokestatic  #1329               // Method net/minecraft/world/entity/ai/attributes/DefaultAttributes.getSupplier:(Lnet/minecraft/world/entity/EntityType;)Lnet/minecraft/world/entity/ai/attributes/AttributeSupplier;
35: astore_2
36: new           #1331               // class io/papermc/paper/attribute/UnmodifiableAttributeMap
39: dup
40: aload_2
41: invokespecial #1334               // Method io/papermc/paper/attribute/UnmodifiableAttributeMap."<init>":(Lnet/minecraft/world/entity/ai/attributes/AttributeSupplier;)V
44: areturn
```

## getInternalPotionData(Lorg/bukkit/NamespacedKey;)Lorg/bukkit/potion/PotionType$InternalPotionData;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/core/Registry.getOptional(Lnet/minecraft/resources/ResourceLocation;)Ljava/util/Optional;` — 구현

```
0: getstatic     #980                // Field net/minecraft/core/registries/Registries.POTION:Lnet/minecraft/resources/ResourceKey;
3: invokestatic  #983                // Method org/bukkit/craftbukkit/CraftRegistry.getMinecraftRegistry:(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/core/Registry;
6: aload_1
7: invokestatic  #269                // Method org/bukkit/craftbukkit/util/CraftNamespacedKey.toMinecraft:(Lorg/bukkit/NamespacedKey;)Lnet/minecraft/resources/ResourceLocation;
10: invokeinterface #989,  2          // InterfaceMethod net/minecraft/core/Registry.getOptional:(Lnet/minecraft/resources/ResourceLocation;)Ljava/util/Optional;
15: invokevirtual #946                // Method java/util/Optional.orElseThrow:()Ljava/lang/Object;
18: checkcast     #991                // class net/minecraft/world/item/alchemy/Potion
21: astore_2
22: new           #993                // class org/bukkit/craftbukkit/potion/CraftPotionType
25: dup
26: aload_1
27: aload_2
28: invokespecial #996                // Method org/bukkit/craftbukkit/potion/CraftPotionType."<init>":(Lorg/bukkit/NamespacedKey;Lnet/minecraft/world/item/alchemy/Potion;)V
31: areturn
```

## getMaterial(Ljava/lang/String;I)Lorg/bukkit/Material;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/nbt/StringTag.valueOf(Ljava/lang/String;)Lnet/minecraft/nbt/StringTag;` — 구현
  - `net/minecraft/util/datafix/DataFixers.getDataFixer()Lcom/mojang/datafixers/DataFixer;` — 구현

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #295                // String material == null
12: invokestatic  #301                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: iload_2
16: aload_0
17: invokevirtual #305                // Method getDataVersion:()I
20: if_icmpgt     27
23: iconst_1
24: goto          28
27: iconst_0
28: ldc_w         #307                // String Newer version! Server downgrades are not supported!
31: invokestatic  #301                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
34: iload_2
35: aload_0
36: invokevirtual #305                // Method getDataVersion:()I
39: if_icmpne     47
42: aload_1
43: invokestatic  #310                // Method org/bukkit/Material.getMaterial:(Ljava/lang/String;)Lorg/bukkit/Material;
46: areturn
47: new           #312                // class com/mojang/serialization/Dynamic
50: dup
51: getstatic     #317                // Field net/minecraft/nbt/NbtOps.INSTANCE:Lnet/minecraft/nbt/NbtOps;
54: aload_1
55: getstatic     #323                // Field java/util/Locale.ROOT:Ljava/util/Locale;
58: invokevirtual #329                // Method java/lang/String.toLowerCase:(Ljava/util/Locale;)Ljava/lang/String;
61: invokedynamic #341,  0            // InvokeDynamic #0:makeConcatWithConstants:(Ljava/lang/String;)Ljava/lang/String;
66: invokestatic  #347                // Method net/minecraft/nbt/StringTag.valueOf:(Ljava/lang/String;)Lnet/minecraft/nbt/StringTag;
69: invokespecial #350                // Method com/mojang/serialization/Dynamic."<init>":(Lcom/mojang/serialization/DynamicOps;Ljava/lang/Object;)V
72: astore_3
73: invokestatic  #356                // Method net/minecraft/util/datafix/DataFixers.getDataFixer:()Lcom/mojang/datafixers/DataFixer;
76: getstatic     #362                // Field net/minecraft/util/datafix/fixes/References.ITEM_NAME:Lcom/mojang/datafixers/DSL$TypeReference;
79: aload_3
80: iload_2
81: aload_0
82: invokevirtual #305                // Method getDataVersion:()I
85: invokeinterface #368,  5          // InterfaceMethod com/mojang/datafixers/DataFixer.update:(Lcom/mojang/datafixers/DSL$TypeReference;Lcom/mojang/serialization/Dynamic;II)Lcom/mojang/serialization/Dynamic;
90: astore        4
92: aload_3
93: aload         4
95: invokevirtual #372                // Method com/mojang/serialization/Dynamic.equals:(Ljava/lang/Object;)Z
98: ifeq          120
101: invokestatic  #356                // Method net/minecraft/util/datafix/DataFixers.getDataFixer:()Lcom/mojang/datafixers/DataFixer;
104: getstatic     #375                // Field net/minecraft/util/datafix/fixes/References.BLOCK_NAME:Lcom/mojang/datafixers/DSL$TypeReference;
107: aload_3
108: iload_2
109: aload_0
110: invokevirtual #305                // Method getDataVersion:()I
113: invokeinterface #368,  5          // InterfaceMethod com/mojang/datafixers/DataFixer.update:(Lcom/mojang/datafixers/DSL$TypeReference;Lcom/mojang/serialization/Dynamic;II)Lcom/mojang/serialization/Dynamic;
118: astore        4
120: aload         4
122: ldc_w         #377                // String
125: invokevirtual #380                // Method com/mojang/serialization/Dynamic.asString:(Ljava/lang/String;)Ljava/lang/String;
128: invokestatic  #383                // Method org/bukkit/Material.matchMaterial:(Ljava/lang/String;)Lorg/bukkit/Material;
131: areturn
```

## getSpawnEggLayerColor(Lorg/bukkit/entity/EntityType;I)Lorg/bukkit/Color;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/SpawnEggItem.byId(Lnet/minecraft/world/entity/EntityType;)Lnet/minecraft/world/item/SpawnEggItem;` — 없음
  - `net/minecraft/world/item/SpawnEggItem.getColor(I)I` — 없음

```
0: aload_1
1: invokestatic  #1528               // Method org/bukkit/craftbukkit/entity/CraftEntityType.bukkitToMinecraft:(Lorg/bukkit/entity/EntityType;)Lnet/minecraft/world/entity/EntityType;
4: astore_3
5: aload_3
6: invokestatic  #1534               // Method net/minecraft/world/item/SpawnEggItem.byId:(Lnet/minecraft/world/entity/EntityType;)Lnet/minecraft/world/item/SpawnEggItem;
9: astore        4
11: aload         4
13: ifnonnull     20
16: aconst_null
17: goto          29
20: aload         4
22: iload_2
23: invokevirtual #1538               // Method net/minecraft/world/item/SpawnEggItem.getColor:(I)I
26: invokestatic  #1544               // Method org/bukkit/Color.fromRGB:(I)Lorg/bukkit/Color;
29: areturn
```

## getTag(Lio/papermc/paper/registry/tag/TagKey;)Lio/papermc/paper/registry/tag/Tag;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/core/RegistryAccess.registryOrThrow(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/core/Registry;` — 구현
  - `net/minecraft/core/Registry.getTag(Lnet/minecraft/tags/TagKey;)Ljava/util/Optional;` — 구현

```
0: aload_1
1: invokeinterface #1571,  1         // InterfaceMethod io/papermc/paper/registry/tag/TagKey.registryKey:()Lio/papermc/paper/registry/RegistryKey;
6: getstatic     #1576               // Field io/papermc/paper/registry/RegistryKey.ENTITY_TYPE:Lio/papermc/paper/registry/RegistryKey;
9: if_acmpeq     46
12: aload_1
13: invokeinterface #1571,  1         // InterfaceMethod io/papermc/paper/registry/tag/TagKey.registryKey:()Lio/papermc/paper/registry/RegistryKey;
18: getstatic     #1579               // Field io/papermc/paper/registry/RegistryKey.FLUID:Lio/papermc/paper/registry/RegistryKey;
21: if_acmpeq     46
24: new           #1581               // class java/lang/UnsupportedOperationException
27: dup
28: aload_1
29: invokeinterface #1571,  1         // InterfaceMethod io/papermc/paper/registry/tag/TagKey.registryKey:()Lio/papermc/paper/registry/RegistryKey;
34: invokestatic  #724                // Method java/lang/String.valueOf:(Ljava/lang/Object;)Ljava/lang/String;
37: invokedynamic #1584,  0           // InvokeDynamic #16:makeConcatWithConstants:(Ljava/lang/String;)Ljava/lang/String;
42: invokespecial #1585               // Method java/lang/UnsupportedOperationException."<init>":(Ljava/lang/String;)V
45: athrow
46: aload_1
47: invokeinterface #1571,  1         // InterfaceMethod io/papermc/paper/registry/tag/TagKey.registryKey:()Lio/papermc/paper/registry/RegistryKey;
52: invokestatic  #1591               // Method io/papermc/paper/registry/PaperRegistries.registryToNms:(Lio/papermc/paper/registry/RegistryKey;)Lnet/minecraft/resources/ResourceKey;
55: astore_2
56: invokestatic  #550                // Method org/bukkit/craftbukkit/CraftRegistry.getMinecraftRegistry:()Lnet/minecraft/core/RegistryAccess;
59: aload_2
60: invokeinterface #1353,  2         // InterfaceMethod net/minecraft/core/RegistryAccess.registryOrThrow:(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/core/Registry;
65: astore_3
66: aload_3
67: aload_1
68: invokestatic  #1595               // Method io/papermc/paper/registry/PaperRegistries.toNms:(Lio/papermc/paper/registry/tag/TagKey;)Lnet/minecraft/tags/TagKey;
71: invokeinterface #1598,  2         // InterfaceMethod net/minecraft/core/Registry.getTag:(Lnet/minecraft/tags/TagKey;)Ljava/util/Optional;
76: aload_1
77: invokedynamic #1608,  0           // InvokeDynamic #17:apply:(Lio/papermc/paper/registry/tag/TagKey;)Ljava/util/function/Function;
82: invokevirtual #942                // Method java/util/Optional.map:(Ljava/util/function/Function;)Ljava/util/Optional;
85: aconst_null
86: invokevirtual #1611               // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
89: checkcast     #1613               // class io/papermc/paper/registry/tag/Tag
92: areturn
```

## getTimingsServerName()Ljava/lang/String;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드: 없음

```
0: invokestatic  #1021               // Method io/papermc/paper/configuration/GlobalConfiguration.get:()Lio/papermc/paper/configuration/GlobalConfiguration;
3: getfield      #1025               // Field io/papermc/paper/configuration/GlobalConfiguration.timings:Lio/papermc/paper/configuration/GlobalConfiguration$Timings;
6: getfield      #1028               // Field io/papermc/paper/configuration/GlobalConfiguration$Timings.serverName:Ljava/lang/String;
9: areturn
```

## hasDefaultEntityAttributes(Lorg/bukkit/NamespacedKey;)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/core/DefaultedRegistry.get(Lnet/minecraft/resources/ResourceLocation;)Ljava/lang/Object;` — 없음
  - `net/minecraft/world/entity/ai/attributes/DefaultAttributes.hasSupplier(Lnet/minecraft/world/entity/EntityType;)Z` — 클래스 없음

```
0: getstatic     #1306               // Field net/minecraft/core/registries/BuiltInRegistries.ENTITY_TYPE:Lnet/minecraft/core/DefaultedRegistry;
3: aload_1
4: invokestatic  #269                // Method org/bukkit/craftbukkit/util/CraftNamespacedKey.toMinecraft:(Lorg/bukkit/NamespacedKey;)Lnet/minecraft/resources/ResourceLocation;
7: invokeinterface #1311,  2         // InterfaceMethod net/minecraft/core/DefaultedRegistry.get:(Lnet/minecraft/resources/ResourceLocation;)Ljava/lang/Object;
12: checkcast     #927                // class net/minecraft/world/entity/EntityType
15: invokestatic  #1317               // Method net/minecraft/world/entity/ai/attributes/DefaultAttributes.hasSupplier:(Lnet/minecraft/world/entity/EntityType;)Z
18: ireturn
```

## loadAdvancement(Lorg/bukkit/NamespacedKey;Ljava/lang/String;)Lorg/bukkit/advancement/Advancement;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/core/RegistryAccess.createSerializationContext(Lcom/mojang/serialization/DynamicOps;)Lnet/minecraft/resources/RegistryOps;` — 없음
  - `net/minecraft/server/MinecraftServer.getServer()Lnet/minecraft/server/MinecraftServer;` — 구현
  - `net/minecraft/server/MinecraftServer.getAdvancements()Lnet/minecraft/server/ServerAdvancementManager;` — 없음
  - `net/minecraft/advancements/AdvancementHolder.<init>(Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/advancements/Advancement;)V` — 구현
  - `net/minecraft/server/ServerAdvancementManager.tree()Lnet/minecraft/advancements/AdvancementTree;` — 클래스 없음
  - `net/minecraft/advancements/AdvancementTree.addAll(Ljava/util/Collection;)V` — 클래스 없음
  - `net/minecraft/advancements/AdvancementTree.get(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/advancements/AdvancementNode;` — 클래스 없음
  - `net/minecraft/advancements/AdvancementNode.root()Lnet/minecraft/advancements/AdvancementNode;` — 클래스 없음
  - `net/minecraft/advancements/AdvancementNode.holder()Lnet/minecraft/advancements/AdvancementHolder;` — 클래스 없음
  - `net/minecraft/advancements/AdvancementHolder.value()Lnet/minecraft/advancements/Advancement;` — 없음
  - `net/minecraft/advancements/Advancement.display()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/advancements/TreeNodePosition.run(Lnet/minecraft/advancements/AdvancementNode;)V` — 클래스 없음
  - `net/minecraft/server/MinecraftServer.getPlayerList()Lnet/minecraft/server/players/PlayerList;` — 구현
  - `net/minecraft/server/players/PlayerList.getPlayers()Ljava/util/List;` — 구현

```
0: aload_1
1: invokestatic  #526                // Method org/bukkit/Bukkit.getAdvancement:(Lorg/bukkit/NamespacedKey;)Lorg/bukkit/advancement/Advancement;
4: ifnonnull     11
7: iconst_1
8: goto          12
11: iconst_0
12: ldc_w         #528                // String Advancement %s already exists
15: aload_1
16: invokestatic  #531                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;)V
19: aload_1
20: invokestatic  #269                // Method org/bukkit/craftbukkit/util/CraftNamespacedKey.toMinecraft:(Lorg/bukkit/NamespacedKey;)Lnet/minecraft/resources/ResourceLocation;
23: astore_3
24: getstatic     #537                // Field net/minecraft/server/ServerAdvancementManager.GSON:Lcom/google/gson/Gson;
27: aload_2
28: ldc_w         #539                // class com/google/gson/JsonElement
31: invokevirtual #545                // Method com/google/gson/Gson.fromJson:(Ljava/lang/String;Ljava/lang/Class;)Ljava/lang/Object;
34: checkcast     #539                // class com/google/gson/JsonElement
37: astore        4
39: invokestatic  #550                // Method org/bukkit/craftbukkit/CraftRegistry.getMinecraftRegistry:()Lnet/minecraft/core/RegistryAccess;
42: getstatic     #555                // Field com/mojang/serialization/JsonOps.INSTANCE:Lcom/mojang/serialization/JsonOps;
45: invokeinterface #559,  2          // InterfaceMethod net/minecraft/core/RegistryAccess.createSerializationContext:(Lcom/mojang/serialization/DynamicOps;)Lnet/minecraft/resources/RegistryOps;
50: astore        5
52: getstatic     #565                // Field net/minecraft/advancements/Advancement.CODEC:Lcom/mojang/serialization/Codec;
55: aload         5
57: aload         4
59: invokeinterface #570,  3          // InterfaceMethod com/mojang/serialization/Codec.parse:(Lcom/mojang/serialization/DynamicOps;Ljava/lang/Object;)Lcom/mojang/serialization/DataResult;
64: invokedynamic #588,  0            // InvokeDynamic #1:apply:()Ljava/util/function/Function;
69: invokeinterface #594,  2          // InterfaceMethod com/mojang/serialization/DataResult.getOrThrow:(Ljava/util/function/Function;)Ljava/lang/Object;
74: checkcast     #561                // class net/minecraft/advancements/Advancement
77: astore        6
79: aload         6
81: ifnull        312
84: invokestatic  #598                // Method com/google/common/collect/ImmutableMap.builder:()Lcom/google/common/collect/ImmutableMap$Builder;
87: astore        7
89: aload         7
91: invokestatic  #498                // Method net/minecraft/server/MinecraftServer.getServer:()Lnet/minecraft/server/MinecraftServer;
94: invokevirtual #602                // Method net/minecraft/server/MinecraftServer.getAdvancements:()Lnet/minecraft/server/ServerAdvancementManager;
97: getfield      #605                // Field net/minecraft/server/ServerAdvancementManager.advancements:Ljava/util/Map;
100: invokevirtual #609                // Method com/google/common/collect/ImmutableMap$Builder.putAll:(Ljava/util/Map;)Lcom/google/common/collect/ImmutableMap$Builder;
103: pop
104: new           #611                // class net/minecraft/advancements/AdvancementHolder
107: dup
108: aload_3
109: aload         6
111: invokespecial #614                // Method net/minecraft/advancements/AdvancementHolder."<init>":(Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/advancements/Advancement;)V
114: astore        8
116: aload         7
118: aload_3
119: aload         8
121: invokevirtual #618                // Method com/google/common/collect/ImmutableMap$Builder.put:(Ljava/lang/Object;Ljava/lang/Object;)Lcom/google/common/collect/ImmutableMap$Builder;
124: pop
125: invokestatic  #498                // Method net/minecraft/server/MinecraftServer.getServer:()Lnet/minecraft/server/MinecraftServer;
128: invokevirtual #602                // Method net/minecraft/server/MinecraftServer.getAdvancements:()Lnet/minecraft/server/ServerAdvancementManager;
131: aload         7
133: invokevirtual #622                // Method com/google/common/collect/ImmutableMap$Builder.build:()Lcom/google/common/collect/ImmutableMap;
136: putfield      #605                // Field net/minecraft/server/ServerAdvancementManager.advancements:Ljava/util/Map;
139: invokestatic  #498                // Method net/minecraft/server/MinecraftServer.getServer:()Lnet/minecraft/server/MinecraftServer;
142: invokevirtual #602                // Method net/minecraft/server/MinecraftServer.getAdvancements:()Lnet/minecraft/server/ServerAdvancementManager;
145: invokevirtual #626                // Method net/minecraft/server/ServerAdvancementManager.tree:()Lnet/minecraft/advancements/AdvancementTree;
148: astore        9
150: aload         9
152: aload         8
154: invokestatic  #632                // InterfaceMethod java/util/List.of:(Ljava/lang/Object;)Ljava/util/List;
157: invokevirtual #638                // Method net/minecraft/advancements/AdvancementTree.addAll:(Ljava/util/Collection;)V
160: aload         9
162: aload_3
163: invokevirtual #641                // Method net/minecraft/advancements/AdvancementTree.get:(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/advancements/AdvancementNode;
166: astore        10
168: aload         10
170: ifnull        202
173: aload         10
175: invokevirtual #647                // Method net/minecraft/advancements/AdvancementNode.root:()Lnet/minecraft/advancements/AdvancementNode;
178: astore        11
180: aload         11
182: invokevirtual #651                // Method net/minecraft/advancements/AdvancementNode.holder:()Lnet/minecraft/advancements/AdvancementHolder;
185: invokevirtual #655                // Method net/minecraft/advancements/AdvancementHolder.value:()Lnet/minecraft/advancements/Advancement;
188: invokevirtual #659                // Method net/minecraft/advancements/Advancement.display:()Ljava/util/Optional;
191: invokevirtual #664                // Method java/util/Optional.isPresent:()Z
194: ifeq          202
197: aload         11
... (생략)
```

## modifyItemStack(Lorg/bukkit/inventory/ItemStack;Ljava/lang/String;)Lorg/bukkit/inventory/ItemStack;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/MinecraftServer.getDefaultRegistryAccess()Lnet/minecraft/core/RegistryAccess;` — 없음
  - `net/minecraft/commands/Commands.createValidationContext(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/commands/CommandBuildContext;` — 클래스 없음
  - `net/minecraft/commands/arguments/item/ItemParser.<init>(Lnet/minecraft/core/HolderLookup$Provider;)V` — 클래스 없음
  - `net/minecraft/commands/arguments/item/ItemParser.parse(Lcom/mojang/brigadier/StringReader;)Lnet/minecraft/commands/arguments/item/ItemParser$ItemResult;` — 클래스 없음
  - `net/minecraft/commands/arguments/item/ItemParser$ItemResult.components()Lnet/minecraft/core/component/DataComponentPatch;` — 클래스 없음
  - `net/minecraft/world/item/ItemStack.applyComponents(Lnet/minecraft/core/component/DataComponentPatch;)V` — 구현

```
0: aload_1
1: invokestatic  #420                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
4: astore_3
5: aload_3
6: new           #23                 // class net/minecraft/commands/arguments/item/ItemParser
9: dup
10: invokestatic  #426                // Method net/minecraft/server/MinecraftServer.getDefaultRegistryAccess:()Lnet/minecraft/core/RegistryAccess;
13: invokestatic  #432                // Method net/minecraft/commands/Commands.createValidationContext:(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/commands/CommandBuildContext;
16: invokespecial #435                // Method net/minecraft/commands/arguments/item/ItemParser."<init>":(Lnet/minecraft/core/HolderLookup$Provider;)V
19: new           #437                // class com/mojang/brigadier/StringReader
22: dup
23: aload_2
24: invokespecial #440                // Method com/mojang/brigadier/StringReader."<init>":(Ljava/lang/String;)V
27: invokevirtual #444                // Method net/minecraft/commands/arguments/item/ItemParser.parse:(Lcom/mojang/brigadier/StringReader;)Lnet/minecraft/commands/arguments/item/ItemParser$ItemResult;
30: invokevirtual #448                // Method net/minecraft/commands/arguments/item/ItemParser$ItemResult.components:()Lnet/minecraft/core/component/DataComponentPatch;
33: invokevirtual #454                // Method net/minecraft/world/item/ItemStack.applyComponents:(Lnet/minecraft/core/component/DataComponentPatch;)V
36: goto          61
39: astore        4
41: invokestatic  #462                // Method com/mojang/logging/LogUtils.getClassLogger:()Lorg/slf4j/Logger;
44: ldc_w         #464                // String Exception modifying ItemStack
47: new           #466                // class java/lang/Throwable
50: dup
51: aload         4
53: invokespecial #469                // Method java/lang/Throwable."<init>":(Ljava/lang/Throwable;)V
56: invokeinterface #475,  3          // InterfaceMethod org/slf4j/Logger.error:(Ljava/lang/String;Ljava/lang/Throwable;)V
61: aload_1
62: aload_3
63: invokestatic  #479                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.getItemMeta:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/inventory/meta/ItemMeta;
66: invokevirtual #483                // Method org/bukkit/inventory/ItemStack.setItemMeta:(Lorg/bukkit/inventory/meta/ItemMeta;)Z
69: pop
70: aload_1
71: areturn
```

## plainComponentSerializer()Lnet/kyori/adventure/text/serializer/plain/PlainComponentSerializer;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드: 없음

```
0: getstatic     #129                // Field io/papermc/paper/adventure/PaperAdventure.PLAIN:Lnet/kyori/adventure/text/serializer/plain/PlainComponentSerializer;
3: areturn
```

## processClass(Lorg/bukkit/plugin/PluginDescriptionFile;Ljava/lang/String;[B)[B

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드: 없음

```
0: getstatic     #830                // Field DISABLE_OLD_API_SUPPORT:Z
3: ifeq          11
6: aload_3
7: invokestatic  #865                // Method io/papermc/paper/pluginremap/reflect/ReflectionRemapper.processClass:([B)[B
10: areturn
11: aload_0
12: getfield      #103                // Field commodore:Lorg/bukkit/craftbukkit/util/Commodore;
15: aload_3
16: aload_1
17: invokevirtual #868                // Method org/bukkit/plugin/PluginDescriptionFile.getName:()Ljava/lang/String;
20: aload_1
21: invokevirtual #795                // Method org/bukkit/plugin/PluginDescriptionFile.getAPIVersion:()Ljava/lang/String;
24: invokestatic  #801                // Method org/bukkit/craftbukkit/util/ApiVersion.getOrCreateVersion:(Ljava/lang/String;)Lorg/bukkit/craftbukkit/util/ApiVersion;
27: invokestatic  #871                // Method org/bukkit/Bukkit.getServer:()Lorg/bukkit/Server;
30: checkcast     #807                // class org/bukkit/craftbukkit/CraftServer
33: getfield      #875                // Field org/bukkit/craftbukkit/CraftServer.activeCompatibilities:Ljava/util/Set;
36: invokevirtual #879                // Method org/bukkit/craftbukkit/util/Commodore.convert:([BLjava/lang/String;Lorg/bukkit/craftbukkit/util/ApiVersion;Ljava/util/Set;)[B
39: astore_3
40: goto          66
43: astore        4
45: invokestatic  #715                // Method org/bukkit/Bukkit.getLogger:()Ljava/util/logging/Logger;
48: getstatic     #721                // Field java/util/logging/Level.SEVERE:Ljava/util/logging/Level;
51: aload_1
52: invokevirtual #845                // Method org/bukkit/plugin/PluginDescriptionFile.getFullName:()Ljava/lang/String;
55: aload_2
56: invokedynamic #884,  0            // InvokeDynamic #8:makeConcatWithConstants:(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
61: aload         4
63: invokevirtual #733                // Method java/util/logging/Logger.log:(Ljava/util/logging/Level;Ljava/lang/String;Ljava/lang/Throwable;)V
66: aload_3
67: areturn
```

## removeAdvancement(Lorg/bukkit/NamespacedKey;)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드: 없음

```
0: new           #494                // class java/io/File
3: dup
4: invokestatic  #678                // Method getBukkitDataPackFolder:()Ljava/io/File;
7: getstatic     #681                // Field java/io/File.separator:Ljava/lang/String;
10: aload_1
11: invokevirtual #684                // Method org/bukkit/NamespacedKey.getNamespace:()Ljava/lang/String;
14: getstatic     #681                // Field java/io/File.separator:Ljava/lang/String;
17: getstatic     #681                // Field java/io/File.separator:Ljava/lang/String;
20: aload_1
21: invokevirtual #686                // Method org/bukkit/NamespacedKey.getKey:()Ljava/lang/String;
24: invokedynamic #691,  0            // InvokeDynamic #2:makeConcatWithConstants:(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
29: invokespecial #518                // Method java/io/File."<init>":(Ljava/io/File;Ljava/lang/String;)V
32: astore_2
33: aload_2
34: invokevirtual #786                // Method java/io/File.delete:()Z
37: ireturn
```

## reportTimings()V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드: 없음

```
0: invokestatic  #275                // Method co/aikar/timings/TimingsExport.reportTimings:()V
3: return
```

## serializeEntity(Lorg/bukkit/entity/Entity;)[B

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/nbt/CompoundTag.<init>()V` — 구현
  - `net/minecraft/world/entity/Entity.serializeEntity(Lnet/minecraft/nbt/CompoundTag;)Z` — 없음

```
0: aload_1
1: ldc_w         #1037               // String null cannot be serialized
4: invokestatic  #1040               // Method com/google/common/base/Preconditions.checkNotNull:(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
7: pop
8: aload_1
9: instanceof    #1181               // class org/bukkit/craftbukkit/entity/CraftEntity
12: ldc_w         #1183               // String only CraftEntities can be serialized
15: invokestatic  #301                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
18: new           #1058               // class net/minecraft/nbt/CompoundTag
21: dup
22: invokespecial #1184               // Method net/minecraft/nbt/CompoundTag."<init>":()V
25: astore_2
26: aload_1
27: checkcast     #1181               // class org/bukkit/craftbukkit/entity/CraftEntity
30: invokevirtual #1188               // Method org/bukkit/craftbukkit/entity/CraftEntity.getHandle:()Lnet/minecraft/world/entity/Entity;
33: aload_2
34: invokevirtual #1193               // Method net/minecraft/world/entity/Entity.serializeEntity:(Lnet/minecraft/nbt/CompoundTag;)Z
37: pop
38: aload_0
39: aload_2
40: invokevirtual #1062               // Method serializeNbtToBytes:(Lnet/minecraft/nbt/CompoundTag;)[B
43: areturn
```

## serializeItem(Lorg/bukkit/inventory/ItemStack;)[B

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/MinecraftServer.getServer()Lnet/minecraft/server/MinecraftServer;` — 구현
  - `net/minecraft/server/MinecraftServer.registryAccess()Lnet/minecraft/core/RegistryAccess$Frozen;` — 구현
  - `net/minecraft/world/item/ItemStack.save(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/nbt/Tag;` — 없음

```
0: aload_1
1: ldc_w         #1037               // String null cannot be serialized
4: invokestatic  #1040               // Method com/google/common/base/Preconditions.checkNotNull:(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
7: pop
8: aload_1
9: invokevirtual #1043               // Method org/bukkit/inventory/ItemStack.getType:()Lorg/bukkit/Material;
12: getstatic     #243                // Field org/bukkit/Material.AIR:Lorg/bukkit/Material;
15: if_acmpeq     22
18: iconst_1
19: goto          23
22: iconst_0
23: ldc_w         #1045               // String air cannot be serialized
26: invokestatic  #301                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
29: aload_0
30: aload_1
31: instanceof    #416                // class org/bukkit/craftbukkit/inventory/CraftItemStack
34: ifeq          47
37: aload_1
38: checkcast     #416                // class org/bukkit/craftbukkit/inventory/CraftItemStack
41: getfield      #1048               // Field org/bukkit/craftbukkit/inventory/CraftItemStack.handle:Lnet/minecraft/world/item/ItemStack;
44: goto          51
47: aload_1
48: invokestatic  #420                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
51: invokestatic  #498                // Method net/minecraft/server/MinecraftServer.getServer:()Lnet/minecraft/server/MinecraftServer;
54: invokevirtual #1052               // Method net/minecraft/server/MinecraftServer.registryAccess:()Lnet/minecraft/core/RegistryAccess$Frozen;
57: invokevirtual #1056               // Method net/minecraft/world/item/ItemStack.save:(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/nbt/Tag;
60: checkcast     #1058               // class net/minecraft/nbt/CompoundTag
63: invokevirtual #1062               // Method serializeNbtToBytes:(Lnet/minecraft/nbt/CompoundTag;)[B
66: areturn
```

## serializeItemAsJson(Lorg/bukkit/inventory/ItemStack;)Lcom/google/gson/JsonObject;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/MinecraftServer.getServer()Lnet/minecraft/server/MinecraftServer;` — 구현
  - `net/minecraft/server/MinecraftServer.registryAccess()Lnet/minecraft/core/RegistryAccess$Frozen;` — 구현
  - `net/minecraft/core/RegistryAccess$Frozen.createSerializationContext(Lcom/mojang/serialization/DynamicOps;)Lnet/minecraft/resources/RegistryOps;` — 없음

```
0: aload_1
1: ldc_w         #1104               // String Cannot serialize empty ItemStack
4: invokestatic  #1040               // Method com/google/common/base/Preconditions.checkNotNull:(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
7: pop
8: aload_1
9: invokevirtual #1107               // Method org/bukkit/inventory/ItemStack.isEmpty:()Z
12: ifne          19
15: iconst_1
16: goto          20
19: iconst_0
20: ldc_w         #1104               // String Cannot serialize empty ItemStack
23: invokestatic  #301                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
26: invokestatic  #498                // Method net/minecraft/server/MinecraftServer.getServer:()Lnet/minecraft/server/MinecraftServer;
29: invokevirtual #1052               // Method net/minecraft/server/MinecraftServer.registryAccess:()Lnet/minecraft/core/RegistryAccess$Frozen;
32: astore_2
33: aload_2
34: getstatic     #555                // Field com/mojang/serialization/JsonOps.INSTANCE:Lcom/mojang/serialization/JsonOps;
37: invokeinterface #1108,  2         // InterfaceMethod net/minecraft/core/RegistryAccess$Frozen.createSerializationContext:(Lcom/mojang/serialization/DynamicOps;)Lnet/minecraft/resources/RegistryOps;
42: astore_3
43: getstatic     #1114               // Field net/minecraft/world/item/component/CustomData.SERIALIZE_CUSTOM_AS_SNBT:Ljava/lang/ThreadLocal;
46: iconst_1
47: invokestatic  #1119               // Method java/lang/Boolean.valueOf:(Z)Ljava/lang/Boolean;
50: invokevirtual #1124               // Method java/lang/ThreadLocal.set:(Ljava/lang/Object;)V
53: getstatic     #1125               // Field net/minecraft/world/item/ItemStack.CODEC:Lcom/mojang/serialization/Codec;
56: aload_3
57: aload_1
58: invokestatic  #1128               // Method org/bukkit/craftbukkit/inventory/CraftItemStack.unwrap:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
61: invokeinterface #1131,  3         // InterfaceMethod com/mojang/serialization/Codec.encodeStart:(Lcom/mojang/serialization/DynamicOps;Ljava/lang/Object;)Lcom/mojang/serialization/DataResult;
66: invokeinterface #1133,  1         // InterfaceMethod com/mojang/serialization/DataResult.getOrThrow:()Ljava/lang/Object;
71: checkcast     #539                // class com/google/gson/JsonElement
74: invokevirtual #1137               // Method com/google/gson/JsonElement.getAsJsonObject:()Lcom/google/gson/JsonObject;
77: astore        4
79: getstatic     #1114               // Field net/minecraft/world/item/component/CustomData.SERIALIZE_CUSTOM_AS_SNBT:Ljava/lang/ThreadLocal;
82: iconst_0
83: invokestatic  #1119               // Method java/lang/Boolean.valueOf:(Z)Ljava/lang/Boolean;
86: invokevirtual #1124               // Method java/lang/ThreadLocal.set:(Ljava/lang/Object;)V
89: goto          107
92: astore        5
94: getstatic     #1114               // Field net/minecraft/world/item/component/CustomData.SERIALIZE_CUSTOM_AS_SNBT:Ljava/lang/ThreadLocal;
97: iconst_0
98: invokestatic  #1119               // Method java/lang/Boolean.valueOf:(Z)Ljava/lang/Boolean;
101: invokevirtual #1124               // Method java/lang/ThreadLocal.set:(Ljava/lang/Object;)V
104: aload         5
106: athrow
107: aload         4
109: ldc_w         #1074               // String DataVersion
112: aload_0
113: invokevirtual #305                // Method getDataVersion:()I
116: invokestatic  #1146               // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
119: invokevirtual #1150               // Method com/google/gson/JsonObject.addProperty:(Ljava/lang/String;Ljava/lang/Number;)V
122: aload         4
124: areturn
```

## setBiomeKey(Lorg/bukkit/RegionAccessor;IIILorg/bukkit/NamespacedKey;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/WorldGenLevel.registryAccess()Lnet/minecraft/core/RegistryAccess;` — 없음
  - `net/minecraft/core/RegistryAccess.registryOrThrow(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/core/Registry;` — 구현
  - `net/minecraft/resources/ResourceKey.create(Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/resources/ResourceKey;` — 구현
  - `net/minecraft/core/Registry.getHolderOrThrow(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/core/Holder$Reference;` — 구현

```
0: aload_1
1: checkcast     #1340               // class org/bukkit/craftbukkit/CraftRegionAccessor
4: astore        6
6: aload         6
8: invokevirtual #1343               // Method org/bukkit/craftbukkit/CraftRegionAccessor.getHandle:()Lnet/minecraft/world/level/WorldGenLevel;
11: invokeinterface #1347,  1         // InterfaceMethod net/minecraft/world/level/WorldGenLevel.registryAccess:()Lnet/minecraft/core/RegistryAccess;
16: getstatic     #1350               // Field net/minecraft/core/registries/Registries.BIOME:Lnet/minecraft/resources/ResourceKey;
19: invokeinterface #1353,  2         // InterfaceMethod net/minecraft/core/RegistryAccess.registryOrThrow:(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/core/Registry;
24: getstatic     #1350               // Field net/minecraft/core/registries/Registries.BIOME:Lnet/minecraft/resources/ResourceKey;
27: aload         5
29: invokestatic  #269                // Method org/bukkit/craftbukkit/util/CraftNamespacedKey.toMinecraft:(Lorg/bukkit/NamespacedKey;)Lnet/minecraft/resources/ResourceLocation;
32: invokestatic  #1387               // Method net/minecraft/resources/ResourceKey.create:(Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/resources/ResourceKey;
35: invokeinterface #1391,  2         // InterfaceMethod net/minecraft/core/Registry.getHolderOrThrow:(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/core/Holder$Reference;
40: astore        7
42: aload         6
44: iload_2
45: iload_3
46: iload         4
48: aload         7
50: invokevirtual #1395               // Method org/bukkit/craftbukkit/CraftRegionAccessor.setBiome:(IIILnet/minecraft/core/Holder;)V
53: return
```

## toLegacy(Lorg/bukkit/Material;)Lorg/bukkit/Material;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.util.CraftMagicNumbers`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/util/CraftMagicNumbers.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: invokestatic  #179                // Method org/bukkit/craftbukkit/legacy/CraftLegacy.toLegacy:(Lorg/bukkit/Material;)Lorg/bukkit/Material;
4: areturn
```

