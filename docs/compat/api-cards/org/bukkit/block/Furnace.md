# org.bukkit.block.Furnace

빠진 추상 멤버 3개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getRecipesUsed()Ljava/util/Map;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftFurnace`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftFurnace.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity.getRecipesUsed()Lit/unimi/dsi/fastutil/objects/Object2IntOpenHashMap;` — 없음

```
0: invokestatic  #130                // Method com/google/common/collect/ImmutableMap.builder:()Lcom/google/common/collect/ImmutableMap$Builder;
3: astore_1
4: aload_0
5: invokevirtual #58                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
8: checkcast     #60                 // class net/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity
11: invokevirtual #133                // Method net/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity.getRecipesUsed:()Lit/unimi/dsi/fastutil/objects/Object2IntOpenHashMap;
14: invokevirtual #139                // Method it/unimi/dsi/fastutil/objects/Object2IntOpenHashMap.object2IntEntrySet:()Lit/unimi/dsi/fastutil/objects/Object2IntMap$FastEntrySet;
17: invokeinterface #143,  1          // InterfaceMethod it/unimi/dsi/fastutil/objects/Object2IntMap$FastEntrySet.iterator:()Lit/unimi/dsi/fastutil/objects/ObjectIterator;
22: astore_2
23: aload_2
24: invokeinterface #148,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
29: ifeq          93
32: aload_2
33: invokeinterface #152,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
38: checkcast     #20                 // class java/util/Map$Entry
41: astore_3
42: aload_3
43: invokeinterface #155,  1          // InterfaceMethod java/util/Map$Entry.getKey:()Ljava/lang/Object;
48: checkcast     #157                // class net/minecraft/resources/ResourceLocation
51: invokestatic  #163                // Method org/bukkit/craftbukkit/util/CraftNamespacedKey.fromMinecraft:(Lnet/minecraft/resources/ResourceLocation;)Lorg/bukkit/NamespacedKey;
54: invokestatic  #169                // Method org/bukkit/Bukkit.getRecipe:(Lorg/bukkit/NamespacedKey;)Lorg/bukkit/inventory/Recipe;
57: astore        4
59: aload         4
61: instanceof    #171                // class org/bukkit/inventory/CookingRecipe
64: ifeq          90
67: aload         4
69: checkcast     #171                // class org/bukkit/inventory/CookingRecipe
72: astore        5
74: aload_1
75: aload         5
77: aload_3
78: invokeinterface #174,  1          // InterfaceMethod java/util/Map$Entry.getValue:()Ljava/lang/Object;
83: checkcast     #176                // class java/lang/Integer
86: invokevirtual #180                // Method com/google/common/collect/ImmutableMap$Builder.put:(Ljava/lang/Object;Ljava/lang/Object;)Lcom/google/common/collect/ImmutableMap$Builder;
89: pop
90: goto          23
93: aload_1
94: invokevirtual #184                // Method com/google/common/collect/ImmutableMap$Builder.build:()Lcom/google/common/collect/ImmutableMap;
97: areturn
```

## setRecipeUsedCount(Lorg/bukkit/inventory/CookingRecipe;I)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftFurnace`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftFurnace.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.getRecipeManager()Lnet/minecraft/world/item/crafting/RecipeManager;` — 없음
  - `net/minecraft/server/MinecraftServer.getServer()Lnet/minecraft/server/MinecraftServer;` — 구현
  - `net/minecraft/server/MinecraftServer.getRecipeManager()Lnet/minecraft/world/item/crafting/RecipeManager;` — 없음
  - `net/minecraft/world/item/crafting/RecipeManager.byKey(Lnet/minecraft/resources/ResourceLocation;)Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/item/crafting/RecipeHolder.value()Lnet/minecraft/world/item/crafting/Recipe;` — 구현
  - `net/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity.getRecipesUsed()Lit/unimi/dsi/fastutil/objects/Object2IntOpenHashMap;` — 없음

```
0: aload_1
1: invokevirtual #265                // Method org/bukkit/inventory/CookingRecipe.getKey:()Lorg/bukkit/NamespacedKey;
4: invokestatic  #247                // Method org/bukkit/craftbukkit/util/CraftNamespacedKey.toMinecraft:(Lorg/bukkit/NamespacedKey;)Lnet/minecraft/resources/ResourceLocation;
7: astore_3
8: aload_0
9: invokevirtual #68                 // Method isPlaced:()Z
12: ifeq          28
15: aload_0
16: getfield      #223                // Field org/bukkit/craftbukkit/block/CraftBlockState.world:Lorg/bukkit/craftbukkit/CraftWorld;
19: invokevirtual #229                // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
22: invokevirtual #271                // Method net/minecraft/server/level/ServerLevel.getRecipeManager:()Lnet/minecraft/world/item/crafting/RecipeManager;
25: goto          34
28: invokestatic  #277                // Method net/minecraft/server/MinecraftServer.getServer:()Lnet/minecraft/server/MinecraftServer;
31: invokevirtual #278                // Method net/minecraft/server/MinecraftServer.getRecipeManager:()Lnet/minecraft/world/item/crafting/RecipeManager;
34: aload_3
35: invokevirtual #284                // Method net/minecraft/world/item/crafting/RecipeManager.byKey:(Lnet/minecraft/resources/ResourceLocation;)Ljava/util/Optional;
38: astore        4
40: aload         4
42: invokevirtual #289                // Method java/util/Optional.isPresent:()Z
45: ifeq          69
48: aload         4
50: invokevirtual #292                // Method java/util/Optional.get:()Ljava/lang/Object;
53: checkcast     #294                // class net/minecraft/world/item/crafting/RecipeHolder
56: invokevirtual #298                // Method net/minecraft/world/item/crafting/RecipeHolder.value:()Lnet/minecraft/world/item/crafting/Recipe;
59: instanceof    #300                // class net/minecraft/world/item/crafting/AbstractCookingRecipe
62: ifeq          69
65: iconst_1
66: goto          70
69: iconst_0
70: aload_1
71: invokevirtual #265                // Method org/bukkit/inventory/CookingRecipe.getKey:()Lorg/bukkit/NamespacedKey;
74: invokestatic  #305                // Method java/lang/String.valueOf:(Ljava/lang/Object;)Ljava/lang/String;
77: invokedynamic #317,  0            // InvokeDynamic #0:makeConcatWithConstants:(Ljava/lang/String;)Ljava/lang/String;
82: invokestatic  #216                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
85: iload_2
86: ifle          108
89: aload_0
90: invokevirtual #58                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
93: checkcast     #60                 // class net/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity
96: invokevirtual #133                // Method net/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity.getRecipesUsed:()Lit/unimi/dsi/fastutil/objects/Object2IntOpenHashMap;
99: aload_3
100: iload_2
101: invokevirtual #320                // Method it/unimi/dsi/fastutil/objects/Object2IntOpenHashMap.put:(Ljava/lang/Object;I)I
104: pop
105: goto          123
108: aload_0
109: invokevirtual #58                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
112: checkcast     #60                 // class net/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity
115: invokevirtual #133                // Method net/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity.getRecipesUsed:()Lit/unimi/dsi/fastutil/objects/Object2IntOpenHashMap;
118: aload_3
119: invokevirtual #323                // Method it/unimi/dsi/fastutil/objects/Object2IntOpenHashMap.removeInt:(Ljava/lang/Object;)I
122: pop
123: return
```

## setRecipesUsed(Ljava/util/Map;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftFurnace`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftFurnace.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity.getRecipesUsed()Lit/unimi/dsi/fastutil/objects/Object2IntOpenHashMap;` — 없음

```
0: aload_0
1: invokevirtual #58                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #60                 // class net/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity
7: invokevirtual #133                // Method net/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity.getRecipesUsed:()Lit/unimi/dsi/fastutil/objects/Object2IntOpenHashMap;
10: invokevirtual #335                // Method it/unimi/dsi/fastutil/objects/Object2IntOpenHashMap.clear:()V
13: aload_1
14: aload_0
15: invokedynamic #354,  0            // InvokeDynamic #1:accept:(Lorg/bukkit/craftbukkit/block/CraftFurnace;)Ljava/util/function/BiConsumer;
20: invokeinterface #358,  2          // InterfaceMethod java/util/Map.forEach:(Ljava/util/function/BiConsumer;)V
25: return
```

