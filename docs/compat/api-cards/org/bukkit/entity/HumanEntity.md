# org.bukkit.entity.HumanEntity

빠진 추상 멤버 34개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## discoverRecipe(Lorg/bukkit/NamespacedKey;)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iconst_1
2: anewarray     #1024               // class org/bukkit/NamespacedKey
5: dup
6: iconst_0
7: aload_1
8: aastore
9: invokestatic  #1030               // Method java/util/Arrays.asList:([Ljava/lang/Object;)Ljava/util/List;
12: invokevirtual #1034               // Method discoverRecipes:(Ljava/util/Collection;)I
15: ifeq          22
18: iconst_1
19: goto          23
22: iconst_0
23: ireturn
```

## discoverRecipes(Ljava/util/Collection;)I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/player/Player.awardRecipes(Ljava/util/Collection;)I` — 없음

```
0: aload_0
1: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
4: aload_0
5: aload_1
6: invokevirtual #1041               // Method bukkitKeysToMinecraftRecipes:(Ljava/util/Collection;)Ljava/util/Collection;
9: invokevirtual #1044               // Method net/minecraft/world/entity/player/Player.awardRecipes:(Ljava/util/Collection;)I
12: ireturn
```

## dropItem(Z)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerPlayer.drop(Z)Z` — 없음
  - `net/minecraft/server/level/ServerPlayer.getInventory()Lnet/minecraft/world/entity/player/Inventory;` — 없음
  - `net/minecraft/world/inventory/AbstractContainerMenu.findSlot(Lnet/minecraft/world/Container;I)Ljava/util/OptionalInt;` — 없음

```
0: aload_0
1: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
4: astore_3
5: aload_3
6: instanceof    #198                // class net/minecraft/server/level/ServerPlayer
9: ifeq          20
12: aload_3
13: checkcast     #198                // class net/minecraft/server/level/ServerPlayer
16: astore_2
17: goto          22
20: iconst_0
21: ireturn
22: aload_2
23: iload_1
24: invokevirtual #1156               // Method net/minecraft/server/level/ServerPlayer.drop:(Z)Z
27: istore_3
28: iload_3
29: ifne          34
32: iconst_0
33: ireturn
34: aload_2
35: invokevirtual #1157               // Method net/minecraft/server/level/ServerPlayer.getInventory:()Lnet/minecraft/world/entity/player/Inventory;
38: astore        4
40: aload_2
41: getfield      #145                // Field net/minecraft/world/entity/player/Player.containerMenu:Lnet/minecraft/world/inventory/AbstractContainerMenu;
44: aload         4
46: aload         4
48: getfield      #1162               // Field net/minecraft/world/entity/player/Inventory.selected:I
51: invokevirtual #1166               // Method net/minecraft/world/inventory/AbstractContainerMenu.findSlot:(Lnet/minecraft/world/Container;I)Ljava/util/OptionalInt;
54: astore        5
56: aload         5
58: aload_2
59: aload         4
61: invokedynamic #1176,  0           // InvokeDynamic #5:accept:(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/player/Inventory;)Ljava/util/function/IntConsumer;
66: invokevirtual #1182               // Method java/util/OptionalInt.ifPresent:(Ljava/util/function/IntConsumer;)V
69: iconst_1
70: ireturn
```

## fireworkBoost(Lorg/bukkit/inventory/ItemStack;)Lorg/bukkit/entity/Firework;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/player/Player.level()Lnet/minecraft/world/level/Level;` — 없음
  - `net/minecraft/world/entity/projectile/FireworkRocketEntity.<init>(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;)V` — 구현
  - `net/minecraft/world/level/Level.addFreshEntity(Lnet/minecraft/world/entity/Entity;Lorg/bukkit/event/entity/CreatureSpawnEvent$SpawnReason;)Z` — 없음
  - `net/minecraft/world/entity/projectile/FireworkRocketEntity.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1266               // String fireworkItemStack must not be null
12: invokestatic  #267                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: invokevirtual #1269               // Method org/bukkit/inventory/ItemStack.getType:()Lorg/bukkit/Material;
19: getstatic     #1272               // Field org/bukkit/Material.FIREWORK_ROCKET:Lorg/bukkit/Material;
22: if_acmpne     29
25: iconst_1
26: goto          30
29: iconst_0
30: ldc_w         #1274               // String fireworkItemStack must be of type %s
33: getstatic     #1272               // Field org/bukkit/Material.FIREWORK_ROCKET:Lorg/bukkit/Material;
36: invokestatic  #950                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;)V
39: new           #1276               // class net/minecraft/world/entity/projectile/FireworkRocketEntity
42: dup
43: aload_0
44: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
47: invokevirtual #291                // Method net/minecraft/world/entity/player/Player.level:()Lnet/minecraft/world/level/Level;
50: aload_1
51: invokestatic  #162                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
54: aload_0
55: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
58: invokespecial #1279               // Method net/minecraft/world/entity/projectile/FireworkRocketEntity."<init>":(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;)V
61: astore_2
62: aload_0
63: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
66: invokevirtual #291                // Method net/minecraft/world/entity/player/Player.level:()Lnet/minecraft/world/level/Level;
69: aload_2
70: getstatic     #1283               // Field org/bukkit/event/entity/CreatureSpawnEvent$SpawnReason.CUSTOM:Lorg/bukkit/event/entity/CreatureSpawnEvent$SpawnReason;
73: invokevirtual #1287               // Method net/minecraft/world/level/Level.addFreshEntity:(Lnet/minecraft/world/entity/Entity;Lorg/bukkit/event/entity/CreatureSpawnEvent$SpawnReason;)Z
76: istore_3
77: iload_3
78: ifeq          91
81: aload_2
82: invokevirtual #1288               // Method net/minecraft/world/entity/projectile/FireworkRocketEntity.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
85: checkcast     #1290               // class org/bukkit/entity/Firework
88: goto          92
91: aconst_null
92: areturn
```

## getDiscoveredRecipes()Ljava/util/Set;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드: 없음

```
0: invokestatic  #1063               // Method com/google/common/collect/ImmutableSet.of:()Lcom/google/common/collect/ImmutableSet;
3: areturn
```

## getFishHook()Lorg/bukkit/entity/FishHook;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/FishingHook.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 없음

```
0: aload_0
1: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
4: getfield      #249                // Field net/minecraft/world/entity/player/Player.fishing:Lnet/minecraft/world/entity/projectile/FishingHook;
7: ifnonnull     12
10: aconst_null
11: areturn
12: aload_0
13: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
16: getfield      #249                // Field net/minecraft/world/entity/player/Player.fishing:Lnet/minecraft/world/entity/projectile/FishingHook;
19: invokevirtual #255                // Method net/minecraft/world/entity/projectile/FishingHook.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
22: checkcast     #257                // class org/bukkit/entity/FishHook
25: areturn
```

## getItemOnCursor()Lorg/bukkit/inventory/ItemStack;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/inventory/AbstractContainerMenu.getCarried()Lnet/minecraft/world/item/ItemStack;` — 구현

```
0: aload_0
1: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
4: getfield      #145                // Field net/minecraft/world/entity/player/Player.containerMenu:Lnet/minecraft/world/inventory/AbstractContainerMenu;
7: invokevirtual #151                // Method net/minecraft/world/inventory/AbstractContainerMenu.getCarried:()Lnet/minecraft/world/item/ItemStack;
10: invokestatic  #157                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asCraftMirror:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/craftbukkit/inventory/CraftItemStack;
13: areturn
```

## getShoulderEntityLeft()Lorg/bukkit/entity/Entity;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/player/Player.getShoulderEntityLeft()Lnet/minecraft/nbt/CompoundTag;` — 없음
  - `net/minecraft/nbt/CompoundTag.isEmpty()Z` — 구현
  - `net/minecraft/world/entity/player/Player.level()Lnet/minecraft/world/level/Level;` — 없음
  - `net/minecraft/world/entity/EntityType.create(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;` — 구현
  - `net/minecraft/world/entity/Entity.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 구현

```
0: aload_0
1: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
4: invokevirtual #1003               // Method net/minecraft/world/entity/player/Player.getShoulderEntityLeft:()Lnet/minecraft/nbt/CompoundTag;
7: invokevirtual #1008               // Method net/minecraft/nbt/CompoundTag.isEmpty:()Z
10: ifne          53
13: aload_0
14: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
17: invokevirtual #1003               // Method net/minecraft/world/entity/player/Player.getShoulderEntityLeft:()Lnet/minecraft/nbt/CompoundTag;
20: aload_0
21: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
24: invokevirtual #291                // Method net/minecraft/world/entity/player/Player.level:()Lnet/minecraft/world/level/Level;
27: invokestatic  #1120               // Method net/minecraft/world/entity/EntityType.create:(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;
30: astore_1
31: aload_1
32: invokevirtual #320                // Method java/util/Optional.isPresent:()Z
35: ifne          42
38: aconst_null
39: goto          52
42: aload_1
43: invokevirtual #382                // Method java/util/Optional.get:()Ljava/lang/Object;
46: checkcast     #1013               // class net/minecraft/world/entity/Entity
49: invokevirtual #1014               // Method net/minecraft/world/entity/Entity.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
52: areturn
53: aconst_null
54: areturn
```

## getShoulderEntityRight()Lorg/bukkit/entity/Entity;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/player/Player.getShoulderEntityRight()Lnet/minecraft/nbt/CompoundTag;` — 없음
  - `net/minecraft/nbt/CompoundTag.isEmpty()Z` — 구현
  - `net/minecraft/world/entity/player/Player.level()Lnet/minecraft/world/level/Level;` — 없음
  - `net/minecraft/world/entity/EntityType.create(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;` — 구현
  - `net/minecraft/world/entity/Entity.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 구현

```
0: aload_0
1: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
4: invokevirtual #1018               // Method net/minecraft/world/entity/player/Player.getShoulderEntityRight:()Lnet/minecraft/nbt/CompoundTag;
7: invokevirtual #1008               // Method net/minecraft/nbt/CompoundTag.isEmpty:()Z
10: ifne          53
13: aload_0
14: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
17: invokevirtual #1018               // Method net/minecraft/world/entity/player/Player.getShoulderEntityRight:()Lnet/minecraft/nbt/CompoundTag;
20: aload_0
21: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
24: invokevirtual #291                // Method net/minecraft/world/entity/player/Player.level:()Lnet/minecraft/world/level/Level;
27: invokestatic  #1120               // Method net/minecraft/world/entity/EntityType.create:(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;
30: astore_1
31: aload_1
32: invokevirtual #320                // Method java/util/Optional.isPresent:()Z
35: ifne          42
38: aconst_null
39: goto          52
42: aload_1
43: invokevirtual #382                // Method java/util/Optional.get:()Ljava/lang/Object;
46: checkcast     #1013               // class net/minecraft/world/entity/Entity
49: invokevirtual #1014               // Method net/minecraft/world/entity/Entity.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
52: areturn
53: aconst_null
54: areturn
```

## hasDiscoveredRecipe(Lorg/bukkit/NamespacedKey;)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드: 없음

```
0: iconst_0
1: ireturn
```

## openAnvil(Lorg/bukkit/Location;Z)Lorg/bukkit/inventory/InventoryView;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: iload_2
3: getstatic     #835                // Field org/bukkit/Material.ANVIL:Lorg/bukkit/Material;
6: invokevirtual #838                // Method openInventory:(Lorg/bukkit/Location;ZLorg/bukkit/Material;)Lorg/bukkit/inventory/InventoryView;
9: areturn
```

## openCartographyTable(Lorg/bukkit/Location;Z)Lorg/bukkit/inventory/InventoryView;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: iload_2
3: getstatic     #842                // Field org/bukkit/Material.CARTOGRAPHY_TABLE:Lorg/bukkit/Material;
6: invokevirtual #838                // Method openInventory:(Lorg/bukkit/Location;ZLorg/bukkit/Material;)Lorg/bukkit/inventory/InventoryView;
9: areturn
```

## openEnchanting(Lorg/bukkit/Location;Z)Lorg/bukkit/inventory/InventoryView;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/Block.defaultBlockState()Lnet/minecraft/world/level/block/state/BlockState;` — 구현
  - `net/minecraft/world/entity/player/Player.level()Lnet/minecraft/world/level/Level;` — 없음
  - `net/minecraft/world/level/block/state/BlockState.getMenuProvider(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/MenuProvider;` — 없음
  - `net/minecraft/network/chat/Component.translatable(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;` — 구현
  - `net/minecraft/world/SimpleMenuProvider.<init>(Lnet/minecraft/world/inventory/MenuConstructor;Lnet/minecraft/network/chat/Component;)V` — 클래스 없음
  - `net/minecraft/world/entity/player/Player.openMenu(Lnet/minecraft/world/MenuProvider;)Ljava/util/OptionalInt;` — 없음
  - `net/minecraft/world/inventory/AbstractContainerMenu.getBukkitView()Lorg/bukkit/inventory/InventoryView;` — 구현

```
0: aload_1
1: ifnonnull     9
4: aload_0
5: invokevirtual #636                // Method getLocation:()Lorg/bukkit/Location;
8: astore_1
9: iload_2
10: ifne          32
13: aload_1
14: invokevirtual #639                // Method org/bukkit/Location.getBlock:()Lorg/bukkit/block/Block;
17: astore_3
18: aload_3
19: invokeinterface #645,  1          // InterfaceMethod org/bukkit/block/Block.getType:()Lorg/bukkit/Material;
24: getstatic     #672                // Field org/bukkit/Material.ENCHANTING_TABLE:Lorg/bukkit/Material;
27: if_acmpeq     32
30: aconst_null
31: areturn
32: aload_1
33: invokestatic  #287                // Method org/bukkit/craftbukkit/util/CraftLocation.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
36: astore_3
37: getstatic     #674                // Field net/minecraft/world/level/block/Blocks.ENCHANTING_TABLE:Lnet/minecraft/world/level/block/Block;
40: invokevirtual #662                // Method net/minecraft/world/level/block/Block.defaultBlockState:()Lnet/minecraft/world/level/block/state/BlockState;
43: aload_0
44: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
47: invokevirtual #291                // Method net/minecraft/world/entity/player/Player.level:()Lnet/minecraft/world/level/Level;
50: aload_3
51: invokevirtual #666                // Method net/minecraft/world/level/block/state/BlockState.getMenuProvider:(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/MenuProvider;
54: astore        4
56: aload         4
58: ifnonnull     89
61: iload_2
62: ifne          67
65: aconst_null
66: areturn
67: new           #676                // class net/minecraft/world/SimpleMenuProvider
70: dup
71: aload_0
72: aload_3
73: invokedynamic #694,  0            // InvokeDynamic #1:createMenu:(Lorg/bukkit/craftbukkit/entity/CraftHumanEntity;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/inventory/MenuConstructor;
78: ldc_w         #696                // String container.enchant
81: invokestatic  #702                // InterfaceMethod net/minecraft/network/chat/Component.translatable:(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;
84: invokespecial #705                // Method net/minecraft/world/SimpleMenuProvider."<init>":(Lnet/minecraft/world/inventory/MenuConstructor;Lnet/minecraft/network/chat/Component;)V
87: astore        4
89: aload_0
90: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
93: aload         4
95: invokevirtual #508                // Method net/minecraft/world/entity/player/Player.openMenu:(Lnet/minecraft/world/MenuProvider;)Ljava/util/OptionalInt;
98: pop
99: iload_2
100: ifeq          114
103: aload_0
104: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
107: getfield      #145                // Field net/minecraft/world/entity/player/Player.containerMenu:Lnet/minecraft/world/inventory/AbstractContainerMenu;
110: iconst_0
111: putfield      #539                // Field net/minecraft/world/inventory/AbstractContainerMenu.checkReachable:Z
114: aload_0
115: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
118: getfield      #145                // Field net/minecraft/world/entity/player/Player.containerMenu:Lnet/minecraft/world/inventory/AbstractContainerMenu;
121: invokevirtual #479                // Method net/minecraft/world/inventory/AbstractContainerMenu.getBukkitView:()Lorg/bukkit/inventory/InventoryView;
124: areturn
```

## openGrindstone(Lorg/bukkit/Location;Z)Lorg/bukkit/inventory/InventoryView;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: iload_2
3: getstatic     #846                // Field org/bukkit/Material.GRINDSTONE:Lorg/bukkit/Material;
6: invokevirtual #838                // Method openInventory:(Lorg/bukkit/Location;ZLorg/bukkit/Material;)Lorg/bukkit/inventory/InventoryView;
9: areturn
```

## openInventory(Lorg/bukkit/inventory/InventoryView;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/network/protocol/game/ServerboundContainerClosePacket.<init>(I)V` — 구현
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.handleContainerClose(Lnet/minecraft/network/protocol/game/ServerboundContainerClosePacket;Lorg/bukkit/event/inventory/InventoryCloseEvent$Reason;)V` — 없음
  - `net/minecraft/server/level/ServerPlayer.nextContainerCounter()I` — 없음
  - `net/minecraft/server/level/ServerPlayer.isImmobile()Z` — 없음
  - `net/minecraft/network/protocol/game/ClientboundOpenScreenPacket.<init>(ILnet/minecraft/world/inventory/MenuType;Lnet/minecraft/network/chat/Component;)V` — 구현
  - `net/minecraft/server/network/ServerGamePacketListenerImpl.send(Lnet/minecraft/network/protocol/Packet;)V` — 없음
  - `net/minecraft/server/level/ServerPlayer.initMenu(Lnet/minecraft/world/inventory/AbstractContainerMenu;)V` — 없음

```
0: aload_0
1: aload_1
2: invokeinterface #712,  1          // InterfaceMethod org/bukkit/inventory/InventoryView.getPlayer:()Lorg/bukkit/entity/HumanEntity;
7: invokevirtual #713                // Method equals:(Ljava/lang/Object;)Z
10: ldc_w         #715                // String InventoryView must belong to the opening player
13: invokestatic  #267                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
16: aload_0
17: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
20: instanceof    #198                // class net/minecraft/server/level/ServerPlayer
23: ifne          27
26: return
27: aload_0
28: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
31: checkcast     #198                // class net/minecraft/server/level/ServerPlayer
34: getfield      #557                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
37: ifnonnull     41
40: return
41: aload_0
42: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
45: getfield      #145                // Field net/minecraft/world/entity/player/Player.containerMenu:Lnet/minecraft/world/inventory/AbstractContainerMenu;
48: aload_0
49: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
52: getfield      #719                // Field net/minecraft/world/entity/player/Player.inventoryMenu:Lnet/minecraft/world/inventory/InventoryMenu;
55: if_acmpeq     91
58: aload_0
59: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
62: checkcast     #198                // class net/minecraft/server/level/ServerPlayer
65: getfield      #557                // Field net/minecraft/server/level/ServerPlayer.connection:Lnet/minecraft/server/network/ServerGamePacketListenerImpl;
68: new           #721                // class net/minecraft/network/protocol/game/ServerboundContainerClosePacket
71: dup
72: aload_0
73: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
76: getfield      #145                // Field net/minecraft/world/entity/player/Player.containerMenu:Lnet/minecraft/world/inventory/AbstractContainerMenu;
79: getfield      #606                // Field net/minecraft/world/inventory/AbstractContainerMenu.containerId:I
82: invokespecial #724                // Method net/minecraft/network/protocol/game/ServerboundContainerClosePacket."<init>":(I)V
85: getstatic     #728                // Field org/bukkit/event/inventory/InventoryCloseEvent$Reason.OPEN_NEW:Lorg/bukkit/event/inventory/InventoryCloseEvent$Reason;
88: invokevirtual #732                // Method net/minecraft/server/network/ServerGamePacketListenerImpl.handleContainerClose:(Lnet/minecraft/network/protocol/game/ServerboundContainerClosePacket;Lorg/bukkit/event/inventory/InventoryCloseEvent$Reason;)V
91: aload_0
92: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
95: checkcast     #198                // class net/minecraft/server/level/ServerPlayer
98: astore_2
99: aload_1
100: instanceof    #734                // class org/bukkit/craftbukkit/inventory/CraftInventoryView
103: ifeq          117
106: aload_1
107: checkcast     #734                // class org/bukkit/craftbukkit/inventory/CraftInventoryView
110: invokevirtual #737                // Method org/bukkit/craftbukkit/inventory/CraftInventoryView.getHandle:()Lnet/minecraft/world/inventory/AbstractContainerMenu;
113: astore_3
114: goto          134
117: new           #528                // class org/bukkit/craftbukkit/inventory/CraftContainer
120: dup
121: aload_1
122: aload_0
123: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
126: aload_2
127: invokevirtual #562                // Method net/minecraft/server/level/ServerPlayer.nextContainerCounter:()I
130: invokespecial #740                // Method org/bukkit/craftbukkit/inventory/CraftContainer."<init>":(Lorg/bukkit/inventory/InventoryView;Lnet/minecraft/world/entity/player/Player;I)V
133: astore_3
134: aload_2
135: aload_3
136: invokestatic  #571                // Method org/bukkit/craftbukkit/event/CraftEventFactory.callInventoryOpenEventWithTitle:(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/inventory/AbstractContainerMenu;)Lcom/mojang/datafixers/util/Pair;
139: astore        4
141: aload         4
143: invokevirtual #576                // Method com/mojang/datafixers/util/Pair.getSecond:()Ljava/lang/Object;
146: checkcast     #147                // class net/minecraft/world/inventory/AbstractContainerMenu
149: astore_3
150: aload_3
151: ifnonnull     155
154: return
155: aload_1
156: invokeinterface #743,  1          // InterfaceMethod org/bukkit/inventory/InventoryView.getTopInventory:()Lorg/bukkit/inventory/Inventory;
161: invokestatic  #532                // Method org/bukkit/craftbukkit/inventory/CraftContainer.getNotchInventoryType:(Lorg/bukkit/inventory/Inventory;)Lnet/minecraft/world/inventory/MenuType;
164: astore        5
166: aload_1
167: invokeinterface #580,  1          // InterfaceMethod org/bukkit/inventory/InventoryView.title:()Lnet/kyori/adventure/text/Component;
172: astore        6
174: aload         6
176: ifnonnull     195
179: invokestatic  #586                // InterfaceMethod net/kyori/adventure/text/serializer/legacy/LegacyComponentSerializer.legacySection:()Lnet/kyori/adventure/text/serializer/legacy/LegacyComponentSerializer;
182: aload_1
... (생략)
```

## openLoom(Lorg/bukkit/Location;Z)Lorg/bukkit/inventory/InventoryView;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: iload_2
3: getstatic     #850                // Field org/bukkit/Material.LOOM:Lorg/bukkit/Material;
6: invokevirtual #838                // Method openInventory:(Lorg/bukkit/Location;ZLorg/bukkit/Material;)Lorg/bukkit/inventory/InventoryView;
9: areturn
```

## openMerchant(Lorg/bukkit/entity/Villager;Z)Lorg/bukkit/inventory/InventoryView;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ldc_w         #750                // String villager cannot be null
4: invokestatic  #754                // Method com/google/common/base/Preconditions.checkNotNull:(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
7: pop
8: aload_0
9: aload_1
10: iload_2
11: invokevirtual #757                // Method openMerchant:(Lorg/bukkit/inventory/Merchant;Z)Lorg/bukkit/inventory/InventoryView;
14: areturn
```

## openMerchant(Lorg/bukkit/inventory/Merchant;Z)Lorg/bukkit/inventory/InventoryView;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/npc/AbstractVillager.getDisplayName()Lnet/minecraft/network/chat/Component;` — 없음
  - `net/minecraft/world/entity/npc/Villager.getVillagerData()Lnet/minecraft/world/entity/npc/VillagerData;` — 없음
  - `net/minecraft/world/entity/npc/VillagerData.getLevel()I` — 구현
  - `net/minecraft/world/item/trading/Merchant.setTradingPlayer(Lnet/minecraft/world/entity/player/Player;)V` — 없음
  - `net/minecraft/world/item/trading/Merchant.openTradingScreen(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/network/chat/Component;I)V` — 없음
  - `net/minecraft/world/inventory/AbstractContainerMenu.getBukkitView()Lorg/bukkit/inventory/InventoryView;` — 구현

```
0: aload_1
1: ldc_w         #761                // String merchant cannot be null
4: invokestatic  #754                // Method com/google/common/base/Preconditions.checkNotNull:(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
7: pop
8: iload_2
9: ifne          23
12: aload_1
13: invokeinterface #766,  1          // InterfaceMethod org/bukkit/inventory/Merchant.isTrading:()Z
18: ifeq          23
21: aconst_null
22: areturn
23: aload_1
24: invokeinterface #766,  1          // InterfaceMethod org/bukkit/inventory/Merchant.isTrading:()Z
29: ifeq          43
32: aload_1
33: invokeinterface #769,  1          // InterfaceMethod org/bukkit/inventory/Merchant.getTrader:()Lorg/bukkit/entity/HumanEntity;
38: invokeinterface #772,  1          // InterfaceMethod org/bukkit/entity/HumanEntity.closeInventory:()V
43: iconst_1
44: istore        5
46: aload_1
47: instanceof    #774                // class org/bukkit/craftbukkit/entity/CraftAbstractVillager
50: ifeq          98
53: aload_1
54: checkcast     #774                // class org/bukkit/craftbukkit/entity/CraftAbstractVillager
57: invokevirtual #777                // Method org/bukkit/craftbukkit/entity/CraftAbstractVillager.getHandle:()Lnet/minecraft/world/entity/npc/AbstractVillager;
60: astore_3
61: aload_1
62: checkcast     #774                // class org/bukkit/craftbukkit/entity/CraftAbstractVillager
65: invokevirtual #777                // Method org/bukkit/craftbukkit/entity/CraftAbstractVillager.getHandle:()Lnet/minecraft/world/entity/npc/AbstractVillager;
68: invokevirtual #783                // Method net/minecraft/world/entity/npc/AbstractVillager.getDisplayName:()Lnet/minecraft/network/chat/Component;
71: astore        4
73: aload_1
74: instanceof    #785                // class org/bukkit/craftbukkit/entity/CraftVillager
77: ifeq          147
80: aload_1
81: checkcast     #785                // class org/bukkit/craftbukkit/entity/CraftVillager
84: invokevirtual #788                // Method org/bukkit/craftbukkit/entity/CraftVillager.getHandle:()Lnet/minecraft/world/entity/npc/Villager;
87: invokevirtual #794                // Method net/minecraft/world/entity/npc/Villager.getVillagerData:()Lnet/minecraft/world/entity/npc/VillagerData;
90: invokevirtual #798                // Method net/minecraft/world/entity/npc/VillagerData.getLevel:()I
93: istore        5
95: goto          147
98: aload_1
99: instanceof    #16                 // class org/bukkit/craftbukkit/inventory/CraftMerchantCustom
102: ifeq          128
105: aload_1
106: checkcast     #16                 // class org/bukkit/craftbukkit/inventory/CraftMerchantCustom
109: invokevirtual #802                // Method org/bukkit/craftbukkit/inventory/CraftMerchantCustom.getMerchant:()Lorg/bukkit/craftbukkit/inventory/CraftMerchantCustom$MinecraftMerchant;
112: astore_3
113: aload_1
114: checkcast     #16                 // class org/bukkit/craftbukkit/inventory/CraftMerchantCustom
117: invokevirtual #802                // Method org/bukkit/craftbukkit/inventory/CraftMerchantCustom.getMerchant:()Lorg/bukkit/craftbukkit/inventory/CraftMerchantCustom$MinecraftMerchant;
120: invokevirtual #805                // Method org/bukkit/craftbukkit/inventory/CraftMerchantCustom$MinecraftMerchant.getScoreboardDisplayName:()Lnet/minecraft/network/chat/Component;
123: astore        4
125: goto          147
128: new           #807                // class java/lang/IllegalArgumentException
131: dup
132: aload_1
133: invokeinterface #809,  1          // InterfaceMethod org/bukkit/inventory/Merchant.toString:()Ljava/lang/String;
138: invokedynamic #814,  0            // InvokeDynamic #2:makeConcatWithConstants:(Ljava/lang/String;)Ljava/lang/String;
143: invokespecial #817                // Method java/lang/IllegalArgumentException."<init>":(Ljava/lang/String;)V
146: athrow
147: aload_3
148: aload_0
149: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
152: invokeinterface #822,  2          // InterfaceMethod net/minecraft/world/item/trading/Merchant.setTradingPlayer:(Lnet/minecraft/world/entity/player/Player;)V
157: aload_3
158: aload_0
159: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
162: aload         4
164: iload         5
166: invokeinterface #826,  4          // InterfaceMethod net/minecraft/world/item/trading/Merchant.openTradingScreen:(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/network/chat/Component;I)V
171: aload_0
172: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
175: getfield      #145                // Field net/minecraft/world/entity/player/Player.containerMenu:Lnet/minecraft/world/inventory/AbstractContainerMenu;
178: invokevirtual #479                // Method net/minecraft/world/inventory/AbstractContainerMenu.getBukkitView:()Lorg/bukkit/inventory/InventoryView;
181: areturn
```

## openSign(Lorg/bukkit/block/Sign;Lorg/bukkit/block/sign/Side;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: aload_0
2: checkcast     #168                // class org/bukkit/craftbukkit/entity/CraftPlayer
5: aload_2
6: invokestatic  #1147               // Method org/bukkit/craftbukkit/block/CraftSign.openSign:(Lorg/bukkit/block/Sign;Lorg/bukkit/entity/Player;Lorg/bukkit/block/sign/Side;)V
9: return
```

## openSmithingTable(Lorg/bukkit/Location;Z)Lorg/bukkit/inventory/InventoryView;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: iload_2
3: getstatic     #854                // Field org/bukkit/Material.SMITHING_TABLE:Lorg/bukkit/Material;
6: invokevirtual #838                // Method openInventory:(Lorg/bukkit/Location;ZLorg/bukkit/Material;)Lorg/bukkit/inventory/InventoryView;
9: areturn
```

## openStonecutter(Lorg/bukkit/Location;Z)Lorg/bukkit/inventory/InventoryView;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: iload_2
3: getstatic     #858                // Field org/bukkit/Material.STONECUTTER:Lorg/bukkit/Material;
6: invokevirtual #838                // Method openInventory:(Lorg/bukkit/Location;ZLorg/bukkit/Material;)Lorg/bukkit/inventory/InventoryView;
9: areturn
```

## openWorkbench(Lorg/bukkit/Location;Z)Lorg/bukkit/inventory/InventoryView;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/Block.defaultBlockState()Lnet/minecraft/world/level/block/state/BlockState;` — 구현
  - `net/minecraft/world/entity/player/Player.level()Lnet/minecraft/world/level/Level;` — 없음
  - `net/minecraft/world/level/block/state/BlockState.getMenuProvider(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/MenuProvider;` — 없음
  - `net/minecraft/world/entity/player/Player.openMenu(Lnet/minecraft/world/MenuProvider;)Ljava/util/OptionalInt;` — 없음
  - `net/minecraft/world/inventory/AbstractContainerMenu.getBukkitView()Lorg/bukkit/inventory/InventoryView;` — 구현

```
0: aload_1
1: ifnonnull     9
4: aload_0
5: invokevirtual #636                // Method getLocation:()Lorg/bukkit/Location;
8: astore_1
9: iload_2
10: ifne          32
13: aload_1
14: invokevirtual #639                // Method org/bukkit/Location.getBlock:()Lorg/bukkit/block/Block;
17: astore_3
18: aload_3
19: invokeinterface #645,  1          // InterfaceMethod org/bukkit/block/Block.getType:()Lorg/bukkit/Material;
24: getstatic     #651                // Field org/bukkit/Material.CRAFTING_TABLE:Lorg/bukkit/Material;
27: if_acmpeq     32
30: aconst_null
31: areturn
32: aload_0
33: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
36: getstatic     #656                // Field net/minecraft/world/level/block/Blocks.CRAFTING_TABLE:Lnet/minecraft/world/level/block/Block;
39: invokevirtual #662                // Method net/minecraft/world/level/block/Block.defaultBlockState:()Lnet/minecraft/world/level/block/state/BlockState;
42: aload_0
43: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
46: invokevirtual #291                // Method net/minecraft/world/entity/player/Player.level:()Lnet/minecraft/world/level/Level;
49: aload_1
50: invokestatic  #287                // Method org/bukkit/craftbukkit/util/CraftLocation.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
53: invokevirtual #666                // Method net/minecraft/world/level/block/state/BlockState.getMenuProvider:(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/MenuProvider;
56: invokevirtual #508                // Method net/minecraft/world/entity/player/Player.openMenu:(Lnet/minecraft/world/MenuProvider;)Ljava/util/OptionalInt;
59: pop
60: iload_2
61: ifeq          75
64: aload_0
65: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
68: getfield      #145                // Field net/minecraft/world/entity/player/Player.containerMenu:Lnet/minecraft/world/inventory/AbstractContainerMenu;
71: iconst_0
72: putfield      #539                // Field net/minecraft/world/inventory/AbstractContainerMenu.checkReachable:Z
75: aload_0
76: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
79: getfield      #145                // Field net/minecraft/world/entity/player/Player.containerMenu:Lnet/minecraft/world/inventory/AbstractContainerMenu;
82: invokevirtual #479                // Method net/minecraft/world/inventory/AbstractContainerMenu.getBukkitView:()Lorg/bukkit/inventory/InventoryView;
85: areturn
```

## releaseLeftShoulderEntity()Lorg/bukkit/entity/Entity;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/player/Player.getShoulderEntityLeft()Lnet/minecraft/nbt/CompoundTag;` — 없음
  - `net/minecraft/nbt/CompoundTag.isEmpty()Z` — 구현
  - `net/minecraft/world/entity/player/Player.releaseLeftShoulderEntity()Lnet/minecraft/world/entity/Entity;` — 없음
  - `net/minecraft/world/entity/Entity.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 구현

```
0: aload_0
1: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
4: invokevirtual #1003               // Method net/minecraft/world/entity/player/Player.getShoulderEntityLeft:()Lnet/minecraft/nbt/CompoundTag;
7: invokevirtual #1008               // Method net/minecraft/nbt/CompoundTag.isEmpty:()Z
10: ifne          30
13: aload_0
14: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
17: invokevirtual #1011               // Method net/minecraft/world/entity/player/Player.releaseLeftShoulderEntity:()Lnet/minecraft/world/entity/Entity;
20: astore_1
21: aload_1
22: ifnull        30
25: aload_1
26: invokevirtual #1014               // Method net/minecraft/world/entity/Entity.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
29: areturn
30: aconst_null
31: areturn
```

## releaseRightShoulderEntity()Lorg/bukkit/entity/Entity;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/player/Player.getShoulderEntityRight()Lnet/minecraft/nbt/CompoundTag;` — 없음
  - `net/minecraft/nbt/CompoundTag.isEmpty()Z` — 구현
  - `net/minecraft/world/entity/player/Player.releaseRightShoulderEntity()Lnet/minecraft/world/entity/Entity;` — 없음
  - `net/minecraft/world/entity/Entity.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 구현

```
0: aload_0
1: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
4: invokevirtual #1018               // Method net/minecraft/world/entity/player/Player.getShoulderEntityRight:()Lnet/minecraft/nbt/CompoundTag;
7: invokevirtual #1008               // Method net/minecraft/nbt/CompoundTag.isEmpty:()Z
10: ifne          30
13: aload_0
14: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
17: invokevirtual #1020               // Method net/minecraft/world/entity/player/Player.releaseRightShoulderEntity:()Lnet/minecraft/world/entity/Entity;
20: astore_1
21: aload_1
22: ifnull        30
25: aload_1
26: invokevirtual #1014               // Method net/minecraft/world/entity/Entity.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
29: areturn
30: aconst_null
31: areturn
```

## setHurtDirection(F)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
4: fload_1
5: putfield      #182                // Field net/minecraft/world/entity/player/Player.hurtDir:F
8: return
```

## setItemOnCursor(Lorg/bukkit/inventory/ItemStack;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/inventory/AbstractContainerMenu.setCarried(Lnet/minecraft/world/item/ItemStack;)V` — 구현
  - `net/minecraft/world/inventory/AbstractContainerMenu.broadcastCarriedItem()V` — 없음

```
0: aload_1
1: invokestatic  #162                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
4: astore_2
5: aload_0
6: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
9: getfield      #145                // Field net/minecraft/world/entity/player/Player.containerMenu:Lnet/minecraft/world/inventory/AbstractContainerMenu;
12: aload_2
13: invokevirtual #166                // Method net/minecraft/world/inventory/AbstractContainerMenu.setCarried:(Lnet/minecraft/world/item/ItemStack;)V
16: aload_0
17: instanceof    #168                // class org/bukkit/craftbukkit/entity/CraftPlayer
20: ifeq          33
23: aload_0
24: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
27: getfield      #145                // Field net/minecraft/world/entity/player/Player.containerMenu:Lnet/minecraft/world/inventory/AbstractContainerMenu;
30: invokevirtual #172                // Method net/minecraft/world/inventory/AbstractContainerMenu.broadcastCarriedItem:()V
33: return
```

## setShoulderEntityLeft(Lorg/bukkit/entity/Entity;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/nbt/CompoundTag.<init>()V` — 구현
  - `net/minecraft/world/entity/player/Player.setShoulderEntityLeft(Lnet/minecraft/nbt/CompoundTag;)V` — 없음

```
0: aload_0
1: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
4: aload_1
5: ifnonnull     18
8: new           #1005               // class net/minecraft/nbt/CompoundTag
11: dup
12: invokespecial #1127               // Method net/minecraft/nbt/CompoundTag."<init>":()V
15: goto          25
18: aload_1
19: checkcast     #448                // class org/bukkit/craftbukkit/entity/CraftEntity
22: invokevirtual #1130               // Method org/bukkit/craftbukkit/entity/CraftEntity.save:()Lnet/minecraft/nbt/CompoundTag;
25: invokevirtual #1133               // Method net/minecraft/world/entity/player/Player.setShoulderEntityLeft:(Lnet/minecraft/nbt/CompoundTag;)V
28: aload_1
29: ifnull        38
32: aload_1
33: invokeinterface #1136,  1         // InterfaceMethod org/bukkit/entity/Entity.remove:()V
38: return
```

## setShoulderEntityRight(Lorg/bukkit/entity/Entity;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/nbt/CompoundTag.<init>()V` — 구현
  - `net/minecraft/world/entity/player/Player.setShoulderEntityRight(Lnet/minecraft/nbt/CompoundTag;)V` — 없음

```
0: aload_0
1: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
4: aload_1
5: ifnonnull     18
8: new           #1005               // class net/minecraft/nbt/CompoundTag
11: dup
12: invokespecial #1127               // Method net/minecraft/nbt/CompoundTag."<init>":()V
15: goto          25
18: aload_1
19: checkcast     #448                // class org/bukkit/craftbukkit/entity/CraftEntity
22: invokevirtual #1130               // Method org/bukkit/craftbukkit/entity/CraftEntity.save:()Lnet/minecraft/nbt/CompoundTag;
25: invokevirtual #1140               // Method net/minecraft/world/entity/player/Player.setShoulderEntityRight:(Lnet/minecraft/nbt/CompoundTag;)V
28: aload_1
29: ifnull        38
32: aload_1
33: invokeinterface #1136,  1         // InterfaceMethod org/bukkit/entity/Entity.remove:()V
38: return
```

## setWindowProperty(Lorg/bukkit/inventory/InventoryView$Property;I)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드: 없음

```
0: iconst_0
1: ireturn
```

## sleep(Lorg/bukkit/Location;Z)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/player/Player.level()Lnet/minecraft/world/level/Level;` — 없음
  - `net/minecraft/world/level/Level.getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;` — 구현
  - `net/minecraft/world/level/block/state/BlockState.getBlock()Lnet/minecraft/world/level/block/Block;` — 없음
  - `net/minecraft/world/entity/player/Player.startSleepInBed(Lnet/minecraft/core/BlockPos;Z)Lcom/mojang/datafixers/util/Either;` — 없음
  - `net/minecraft/world/level/block/state/BlockState.setValue(Lnet/minecraft/world/level/block/state/properties/Property;Ljava/lang/Comparable;)Ljava/lang/Object;` — 없음
  - `net/minecraft/world/level/Level.setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z` — 구현

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #261                // String Location cannot be null
12: invokestatic  #267                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: invokevirtual #270                // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
19: ifnull        26
22: iconst_1
23: goto          27
26: iconst_0
27: ldc_w         #272                // String Location needs to be in a world
30: invokestatic  #267                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
33: aload_1
34: invokevirtual #270                // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
37: aload_0
38: invokevirtual #273                // Method getWorld:()Lorg/bukkit/World;
41: invokeinterface #279,  2          // InterfaceMethod org/bukkit/World.equals:(Ljava/lang/Object;)Z
46: ldc_w         #281                // String Cannot sleep across worlds
49: invokestatic  #267                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
52: aload_1
53: invokestatic  #287                // Method org/bukkit/craftbukkit/util/CraftLocation.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
56: astore_3
57: aload_0
58: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
61: invokevirtual #291                // Method net/minecraft/world/entity/player/Player.level:()Lnet/minecraft/world/level/Level;
64: aload_3
65: invokevirtual #297                // Method net/minecraft/world/level/Level.getBlockState:(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;
68: astore        4
70: aload         4
72: invokevirtual #303                // Method net/minecraft/world/level/block/state/BlockState.getBlock:()Lnet/minecraft/world/level/block/Block;
75: instanceof    #305                // class net/minecraft/world/level/block/BedBlock
78: ifne          83
81: iconst_0
82: ireturn
83: aload_0
84: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
87: aload_3
88: iload_2
89: invokevirtual #309                // Method net/minecraft/world/entity/player/Player.startSleepInBed:(Lnet/minecraft/core/BlockPos;Z)Lcom/mojang/datafixers/util/Either;
92: invokevirtual #315                // Method com/mojang/datafixers/util/Either.left:()Ljava/util/Optional;
95: invokevirtual #320                // Method java/util/Optional.isPresent:()Z
98: ifeq          103
101: iconst_0
102: ireturn
103: aload         4
105: getstatic     #324                // Field net/minecraft/world/level/block/BedBlock.OCCUPIED:Lnet/minecraft/world/level/block/state/properties/BooleanProperty;
108: iconst_1
109: invokestatic  #330                // Method java/lang/Boolean.valueOf:(Z)Ljava/lang/Boolean;
112: invokevirtual #334                // Method net/minecraft/world/level/block/state/BlockState.setValue:(Lnet/minecraft/world/level/block/state/properties/Property;Ljava/lang/Comparable;)Ljava/lang/Object;
115: checkcast     #299                // class net/minecraft/world/level/block/state/BlockState
118: astore        4
120: aload_0
121: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
124: invokevirtual #291                // Method net/minecraft/world/entity/player/Player.level:()Lnet/minecraft/world/level/Level;
127: aload_3
128: aload         4
130: iconst_4
131: invokevirtual #338                // Method net/minecraft/world/level/Level.setBlock:(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z
134: pop
135: iconst_1
136: ireturn
```

## startRiptideAttack(IFLorg/bukkit/inventory/ItemStack;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/player/Player.startAutoSpinAttack(IFLnet/minecraft/world/item/ItemStack;)V` — 없음

```
0: iload_1
1: ifle          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #363                // String Duration must be greater than 0
12: invokestatic  #267                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: fload_2
16: fconst_0
17: fcmpl
18: iflt          25
21: iconst_1
22: goto          26
25: iconst_0
26: ldc_w         #365                // String Damage must not be negative
29: invokestatic  #267                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
32: aload_0
33: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
36: iload_1
37: fload_2
38: aload_3
39: invokestatic  #162                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
42: invokevirtual #369                // Method net/minecraft/world/entity/player/Player.startAutoSpinAttack:(IFLnet/minecraft/world/item/ItemStack;)V
45: return
```

## undiscoverRecipe(Lorg/bukkit/NamespacedKey;)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iconst_1
2: anewarray     #1024               // class org/bukkit/NamespacedKey
5: dup
6: iconst_0
7: aload_1
8: aastore
9: invokestatic  #1030               // Method java/util/Arrays.asList:([Ljava/lang/Object;)Ljava/util/List;
12: invokevirtual #1051               // Method undiscoverRecipes:(Ljava/util/Collection;)I
15: ifeq          22
18: iconst_1
19: goto          23
22: iconst_0
23: ireturn
```

## undiscoverRecipes(Ljava/util/Collection;)I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/player/Player.resetRecipes(Ljava/util/Collection;)I` — 없음

```
0: aload_0
1: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
4: aload_0
5: aload_1
6: invokevirtual #1041               // Method bukkitKeysToMinecraftRecipes:(Ljava/util/Collection;)Ljava/util/Collection;
9: invokevirtual #1054               // Method net/minecraft/world/entity/player/Player.resetRecipes:(Ljava/util/Collection;)I
12: ireturn
```

## wakeup(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/player/Player.stopSleepInBed(ZZ)V` — 없음

```
0: aload_0
1: invokevirtual #349                // Method isSleeping:()Z
4: ldc_w         #351                // String Cannot wakeup if not sleeping
7: invokestatic  #354                // Method com/google/common/base/Preconditions.checkState:(ZLjava/lang/Object;)V
10: aload_0
11: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
14: iconst_1
15: iload_1
16: invokevirtual #358                // Method net/minecraft/world/entity/player/Player.stopSleepInBed:(ZZ)V
19: return
```

