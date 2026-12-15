# org.bukkit.Server

빠진 추상 멤버 78개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## addRecipe(Lorg/bukkit/inventory/Recipe;)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: iconst_0
3: invokevirtual #2806               // Method addRecipe:(Lorg/bukkit/inventory/Recipe;Z)Z
6: ireturn
```

## addRecipe(Lorg/bukkit/inventory/Recipe;Z)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedPlayerList.reloadRecipeData()V` — 없음

```
0: aload_1
1: instanceof    #2810               // class org/bukkit/craftbukkit/inventory/CraftRecipe
4: ifeq          15
7: aload_1
8: checkcast     #2810               // class org/bukkit/craftbukkit/inventory/CraftRecipe
11: astore_3
12: goto          197
15: aload_1
16: instanceof    #2812               // class org/bukkit/inventory/ShapedRecipe
19: ifeq          33
22: aload_1
23: checkcast     #2812               // class org/bukkit/inventory/ShapedRecipe
26: invokestatic  #2818               // Method org/bukkit/craftbukkit/inventory/CraftShapedRecipe.fromBukkitRecipe:(Lorg/bukkit/inventory/ShapedRecipe;)Lorg/bukkit/craftbukkit/inventory/CraftShapedRecipe;
29: astore_3
30: goto          197
33: aload_1
34: instanceof    #2820               // class org/bukkit/inventory/ShapelessRecipe
37: ifeq          51
40: aload_1
41: checkcast     #2820               // class org/bukkit/inventory/ShapelessRecipe
44: invokestatic  #2825               // Method org/bukkit/craftbukkit/inventory/CraftShapelessRecipe.fromBukkitRecipe:(Lorg/bukkit/inventory/ShapelessRecipe;)Lorg/bukkit/craftbukkit/inventory/CraftShapelessRecipe;
47: astore_3
48: goto          197
51: aload_1
52: instanceof    #2827               // class org/bukkit/inventory/FurnaceRecipe
55: ifeq          69
58: aload_1
59: checkcast     #2827               // class org/bukkit/inventory/FurnaceRecipe
62: invokestatic  #2832               // Method org/bukkit/craftbukkit/inventory/CraftFurnaceRecipe.fromBukkitRecipe:(Lorg/bukkit/inventory/FurnaceRecipe;)Lorg/bukkit/craftbukkit/inventory/CraftFurnaceRecipe;
65: astore_3
66: goto          197
69: aload_1
70: instanceof    #2834               // class org/bukkit/inventory/BlastingRecipe
73: ifeq          87
76: aload_1
77: checkcast     #2834               // class org/bukkit/inventory/BlastingRecipe
80: invokestatic  #2839               // Method org/bukkit/craftbukkit/inventory/CraftBlastingRecipe.fromBukkitRecipe:(Lorg/bukkit/inventory/BlastingRecipe;)Lorg/bukkit/craftbukkit/inventory/CraftBlastingRecipe;
83: astore_3
84: goto          197
87: aload_1
88: instanceof    #2841               // class org/bukkit/inventory/CampfireRecipe
91: ifeq          105
94: aload_1
95: checkcast     #2841               // class org/bukkit/inventory/CampfireRecipe
98: invokestatic  #2846               // Method org/bukkit/craftbukkit/inventory/CraftCampfireRecipe.fromBukkitRecipe:(Lorg/bukkit/inventory/CampfireRecipe;)Lorg/bukkit/craftbukkit/inventory/CraftCampfireRecipe;
101: astore_3
102: goto          197
105: aload_1
106: instanceof    #2848               // class org/bukkit/inventory/SmokingRecipe
109: ifeq          123
112: aload_1
113: checkcast     #2848               // class org/bukkit/inventory/SmokingRecipe
116: invokestatic  #2853               // Method org/bukkit/craftbukkit/inventory/CraftSmokingRecipe.fromBukkitRecipe:(Lorg/bukkit/inventory/SmokingRecipe;)Lorg/bukkit/craftbukkit/inventory/CraftSmokingRecipe;
119: astore_3
120: goto          197
123: aload_1
124: instanceof    #2855               // class org/bukkit/inventory/StonecuttingRecipe
127: ifeq          141
130: aload_1
131: checkcast     #2855               // class org/bukkit/inventory/StonecuttingRecipe
134: invokestatic  #2860               // Method org/bukkit/craftbukkit/inventory/CraftStonecuttingRecipe.fromBukkitRecipe:(Lorg/bukkit/inventory/StonecuttingRecipe;)Lorg/bukkit/craftbukkit/inventory/CraftStonecuttingRecipe;
137: astore_3
138: goto          197
141: aload_1
142: instanceof    #2862               // class org/bukkit/inventory/SmithingTransformRecipe
145: ifeq          159
148: aload_1
149: checkcast     #2862               // class org/bukkit/inventory/SmithingTransformRecipe
152: invokestatic  #2867               // Method org/bukkit/craftbukkit/inventory/CraftSmithingTransformRecipe.fromBukkitRecipe:(Lorg/bukkit/inventory/SmithingTransformRecipe;)Lorg/bukkit/craftbukkit/inventory/CraftSmithingTransformRecipe;
155: astore_3
156: goto          197
159: aload_1
160: instanceof    #2869               // class org/bukkit/inventory/SmithingTrimRecipe
163: ifeq          177
166: aload_1
167: checkcast     #2869               // class org/bukkit/inventory/SmithingTrimRecipe
170: invokestatic  #2874               // Method org/bukkit/craftbukkit/inventory/CraftSmithingTrimRecipe.fromBukkitRecipe:(Lorg/bukkit/inventory/SmithingTrimRecipe;)Lorg/bukkit/craftbukkit/inventory/CraftSmithingTrimRecipe;
173: astore_3
174: goto          197
177: aload_1
... (생략)
```

## advancementIterator()Ljava/util/Iterator;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedServer.getAdvancements()Lnet/minecraft/server/ServerAdvancementManager;` — 없음
  - `net/minecraft/server/ServerAdvancementManager.getAllAdvancements()Ljava/util/Collection;` — 클래스 없음

```
0: aload_0
1: getfield      #510                // Field console:Lnet/minecraft/server/dedicated/DedicatedServer;
4: invokevirtual #4285               // Method net/minecraft/server/dedicated/DedicatedServer.getAdvancements:()Lnet/minecraft/server/ServerAdvancementManager;
7: invokevirtual #4304               // Method net/minecraft/server/ServerAdvancementManager.getAllAdvancements:()Ljava/util/Collection;
10: invokeinterface #2743,  1         // InterfaceMethod java/util/Collection.iterator:()Ljava/util/Iterator;
15: new           #13                 // class org/bukkit/craftbukkit/CraftServer$4
18: dup
19: aload_0
20: invokespecial #4305               // Method org/bukkit/craftbukkit/CraftServer$4."<init>":(Lorg/bukkit/craftbukkit/CraftServer;)V
23: invokestatic  #4247               // Method com/google/common/collect/Iterators.transform:(Ljava/util/Iterator;Lcom/google/common/base/Function;)Ljava/util/Iterator;
26: invokestatic  #4251               // Method com/google/common/collect/Iterators.unmodifiableIterator:(Ljava/util/Iterator;)Lcom/google/common/collect/UnmodifiableIterator;
29: areturn
```

## banIP(Ljava/lang/String;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        15
4: aload_1
5: invokevirtual #3540               // Method java/lang/String.isBlank:()Z
8: ifne          15
11: iconst_1
12: goto          16
15: iconst_0
16: ldc_w         #3611               // String Address cannot be null or blank.
19: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
22: aload_0
23: getstatic     #3615               // Field org/bukkit/BanList$Type.IP:Lorg/bukkit/BanList$Type;
26: invokevirtual #3619               // Method getBanList:(Lorg/bukkit/BanList$Type;)Lorg/bukkit/BanList;
29: aload_1
30: aconst_null
31: aconst_null
32: aconst_null
33: invokeinterface #3623,  5         // InterfaceMethod org/bukkit/BanList.addBan:(Ljava/lang/String;Ljava/lang/String;Ljava/util/Date;Ljava/lang/String;)Lorg/bukkit/BanEntry;
38: pop
39: return
```

## banIP(Ljava/net/InetAddress;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #3631               // String Address cannot be null.
12: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: getstatic     #3615               // Field org/bukkit/BanList$Type.IP:Lorg/bukkit/BanList$Type;
19: invokevirtual #3619               // Method getBanList:(Lorg/bukkit/BanList$Type;)Lorg/bukkit/BanList;
22: checkcast     #3633               // class org/bukkit/craftbukkit/ban/CraftIpBanList
25: aload_1
26: aconst_null
27: aconst_null
28: checkcast     #3635               // class java/util/Date
31: aconst_null
32: invokevirtual #3638               // Method org/bukkit/craftbukkit/ban/CraftIpBanList.addBan:(Ljava/net/InetAddress;Ljava/lang/String;Ljava/util/Date;Ljava/lang/String;)Lorg/bukkit/BanEntry;
35: pop
36: return
```

## clearRecipes()V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedServer.getRecipeManager()Lnet/minecraft/world/item/crafting/RecipeManager;` — 없음
  - `net/minecraft/world/item/crafting/RecipeManager.clearRecipes()V` — 클래스 없음

```
0: aload_0
1: getfield      #510                // Field console:Lnet/minecraft/server/dedicated/DedicatedServer;
4: invokevirtual #2926               // Method net/minecraft/server/dedicated/DedicatedServer.getRecipeManager:()Lnet/minecraft/world/item/crafting/RecipeManager;
7: invokevirtual #3169               // Method net/minecraft/world/item/crafting/RecipeManager.clearRecipes:()V
10: return
```

## craftItem([Lorg/bukkit/inventory/ItemStack;Lorg/bukkit/World;)Lorg/bukkit/inventory/ItemStack;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: aload_2
3: invokevirtual #3085               // Method craftItemResult:([Lorg/bukkit/inventory/ItemStack;Lorg/bukkit/World;)Lorg/bukkit/inventory/ItemCraftResult;
6: invokeinterface #2982,  1         // InterfaceMethod org/bukkit/inventory/ItemCraftResult.getResult:()Lorg/bukkit/inventory/ItemStack;
11: areturn
```

## craftItem([Lorg/bukkit/inventory/ItemStack;Lorg/bukkit/World;Lorg/bukkit/entity/Player;)Lorg/bukkit/inventory/ItemStack;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: aload_2
3: aload_3
4: invokevirtual #2979               // Method craftItemResult:([Lorg/bukkit/inventory/ItemStack;Lorg/bukkit/World;Lorg/bukkit/entity/Player;)Lorg/bukkit/inventory/ItemCraftResult;
7: invokeinterface #2982,  1         // InterfaceMethod org/bukkit/inventory/ItemCraftResult.getResult:()Lorg/bukkit/inventory/ItemStack;
12: areturn
```

## craftItemResult([Lorg/bukkit/inventory/ItemStack;Lorg/bukkit/World;)Lorg/bukkit/inventory/ItemCraftResult;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/crafting/RecipeHolder.value()Lnet/minecraft/world/item/crafting/Recipe;` — 구현
  - `net/minecraft/world/inventory/CraftingContainer.asCraftInput()Lnet/minecraft/world/item/crafting/CraftingInput;` — 없음
  - `net/minecraft/server/level/ServerLevel.registryAccess()Lnet/minecraft/core/RegistryAccess;` — 없음
  - `net/minecraft/world/item/crafting/CraftingRecipe.assemble(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;` — 없음

```
0: aload_2
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #3087               // String world must not be null
12: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_2
16: checkcast     #302                // class org/bukkit/craftbukkit/CraftWorld
19: astore_3
20: aload_0
21: invokevirtual #2967               // Method createInventoryCrafting:()Lnet/minecraft/world/inventory/CraftingContainer;
24: astore        4
26: aload_0
27: aload_1
28: aload         4
30: aload_3
31: invokevirtual #2971               // Method getNMSRecipe:([Lorg/bukkit/inventory/ItemStack;Lnet/minecraft/world/inventory/CraftingContainer;Lorg/bukkit/craftbukkit/CraftWorld;)Ljava/util/Optional;
34: astore        5
36: getstatic     #3014               // Field net/minecraft/world/item/ItemStack.EMPTY:Lnet/minecraft/world/item/ItemStack;
39: astore        6
41: aload         5
43: invokevirtual #3017               // Method java/util/Optional.isPresent:()Z
46: ifeq          84
49: aload         5
51: invokevirtual #3018               // Method java/util/Optional.get:()Ljava/lang/Object;
54: checkcast     #2940               // class net/minecraft/world/item/crafting/RecipeHolder
57: invokevirtual #3027               // Method net/minecraft/world/item/crafting/RecipeHolder.value:()Lnet/minecraft/world/item/crafting/Recipe;
60: checkcast     #3029               // class net/minecraft/world/item/crafting/CraftingRecipe
63: aload         4
65: invokeinterface #3035,  1         // InterfaceMethod net/minecraft/world/inventory/CraftingContainer.asCraftInput:()Lnet/minecraft/world/item/crafting/CraftingInput;
70: aload_3
71: invokevirtual #306                // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
74: invokevirtual #3038               // Method net/minecraft/server/level/ServerLevel.registryAccess:()Lnet/minecraft/core/RegistryAccess;
77: invokeinterface #3042,  3         // InterfaceMethod net/minecraft/world/item/crafting/CraftingRecipe.assemble:(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;
82: astore        6
84: aload_0
85: aload         6
87: invokestatic  #3065               // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asBukkitCopy:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/inventory/ItemStack;
90: aload         4
92: aload_3
93: invokevirtual #306                // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
96: invokevirtual #3069               // Method createItemCraftResult:(Lorg/bukkit/inventory/ItemStack;Lnet/minecraft/world/inventory/CraftingContainer;Lnet/minecraft/server/level/ServerLevel;)Lorg/bukkit/craftbukkit/inventory/CraftItemCraftResult;
99: areturn
```

## craftItemResult([Lorg/bukkit/inventory/ItemStack;Lorg/bukkit/World;Lorg/bukkit/entity/Player;)Lorg/bukkit/inventory/ItemCraftResult;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerPlayer.getInventory()Lnet/minecraft/world/entity/player/Inventory;` — 없음
  - `net/minecraft/world/inventory/CraftingMenu.<init>(ILnet/minecraft/world/entity/player/Inventory;)V` — 구현
  - `net/minecraft/world/inventory/ResultContainer.setRecipeUsed(Lnet/minecraft/world/level/Level;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/crafting/RecipeHolder;)Z` — 클래스 없음
  - `net/minecraft/world/item/crafting/RecipeHolder.value()Lnet/minecraft/world/item/crafting/Recipe;` — 구현
  - `net/minecraft/world/inventory/CraftingContainer.asCraftInput()Lnet/minecraft/world/item/crafting/CraftingInput;` — 없음
  - `net/minecraft/server/level/ServerLevel.registryAccess()Lnet/minecraft/core/RegistryAccess;` — 없음
  - `net/minecraft/world/item/crafting/CraftingRecipe.assemble(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;` — 없음
  - `net/minecraft/world/inventory/CraftingMenu.getBukkitView()Lorg/bukkit/craftbukkit/inventory/CraftInventoryView;` — 없음

```
0: aload_2
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #2984               // String world cannot be null
12: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_3
16: ifnull        23
19: iconst_1
20: goto          24
23: iconst_0
24: ldc_w         #2986               // String player cannot be null
27: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
30: aload_2
31: checkcast     #302                // class org/bukkit/craftbukkit/CraftWorld
34: astore        4
36: aload_3
37: checkcast     #2988               // class org/bukkit/craftbukkit/entity/CraftPlayer
40: astore        5
42: new           #2990               // class net/minecraft/world/inventory/CraftingMenu
45: dup
46: iconst_m1
47: aload         5
49: invokevirtual #2993               // Method org/bukkit/craftbukkit/entity/CraftPlayer.getHandle:()Lnet/minecraft/server/level/ServerPlayer;
52: invokevirtual #2997               // Method net/minecraft/server/level/ServerPlayer.getInventory:()Lnet/minecraft/world/entity/player/Inventory;
55: invokespecial #3000               // Method net/minecraft/world/inventory/CraftingMenu."<init>":(ILnet/minecraft/world/entity/player/Inventory;)V
58: astore        6
60: aload         6
62: getfield      #3004               // Field net/minecraft/world/inventory/CraftingMenu.craftSlots:Lnet/minecraft/world/inventory/TransientCraftingContainer;
65: astore        7
67: aload         6
69: getfield      #3008               // Field net/minecraft/world/inventory/CraftingMenu.resultSlots:Lnet/minecraft/world/inventory/ResultContainer;
72: astore        8
74: aload_0
75: aload_1
76: aload         7
78: aload         4
80: invokevirtual #2971               // Method getNMSRecipe:([Lorg/bukkit/inventory/ItemStack;Lnet/minecraft/world/inventory/CraftingContainer;Lorg/bukkit/craftbukkit/CraftWorld;)Ljava/util/Optional;
83: astore        9
85: getstatic     #3014               // Field net/minecraft/world/item/ItemStack.EMPTY:Lnet/minecraft/world/item/ItemStack;
88: astore        10
90: aload         9
92: invokevirtual #3017               // Method java/util/Optional.isPresent:()Z
95: ifeq          158
98: aload         9
100: invokevirtual #3018               // Method java/util/Optional.get:()Ljava/lang/Object;
103: checkcast     #2940               // class net/minecraft/world/item/crafting/RecipeHolder
106: astore        11
108: aload         8
110: aload         4
112: invokevirtual #306                // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
115: aload         5
117: invokevirtual #2993               // Method org/bukkit/craftbukkit/entity/CraftPlayer.getHandle:()Lnet/minecraft/server/level/ServerPlayer;
120: aload         11
122: invokevirtual #3024               // Method net/minecraft/world/inventory/ResultContainer.setRecipeUsed:(Lnet/minecraft/world/level/Level;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/crafting/RecipeHolder;)Z
125: ifeq          158
128: aload         11
130: invokevirtual #3027               // Method net/minecraft/world/item/crafting/RecipeHolder.value:()Lnet/minecraft/world/item/crafting/Recipe;
133: checkcast     #3029               // class net/minecraft/world/item/crafting/CraftingRecipe
136: aload         7
138: invokeinterface #3035,  1         // InterfaceMethod net/minecraft/world/inventory/CraftingContainer.asCraftInput:()Lnet/minecraft/world/item/crafting/CraftingInput;
143: aload         4
145: invokevirtual #306                // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
148: invokevirtual #3038               // Method net/minecraft/server/level/ServerLevel.registryAccess:()Lnet/minecraft/core/RegistryAccess;
151: invokeinterface #3042,  3         // InterfaceMethod net/minecraft/world/item/crafting/CraftingRecipe.assemble:(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;
156: astore        10
158: aload         7
160: aload         8
162: aload         10
164: aload         6
166: invokevirtual #3047               // Method net/minecraft/world/inventory/CraftingMenu.getBukkitView:()Lorg/bukkit/craftbukkit/inventory/CraftInventoryView;
169: aload         9
171: invokedynamic #3051,  0           // InvokeDynamic #29:apply:()Ljava/util/function/Function;
176: invokevirtual #1426               // Method java/util/Optional.map:(Ljava/util/function/Function;)Ljava/util/Optional;
179: aconst_null
180: invokevirtual #1429               // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
183: instanceof    #3053               // class net/minecraft/world/item/crafting/RepairItemRecipe
186: invokestatic  #3059               // Method org/bukkit/craftbukkit/event/CraftEventFactory.callPreCraftEvent:(Lnet/minecraft/world/inventory/CraftingContainer;Lnet/minecraft/world/Container;Lnet/minecraft/world/item/ItemStack;Lorg/bukkit/inventory/InventoryView;Z)Lnet/minecraft/world/item/ItemStack;
189: astore        11
... (생략)
```

## createBlockData(Lorg/bukkit/Material;Ljava/util/function/Consumer;)Lorg/bukkit/block/data/BlockData;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: invokevirtual #4318               // Method createBlockData:(Lorg/bukkit/Material;)Lorg/bukkit/block/data/BlockData;
5: astore_3
6: aload_2
7: ifnull        17
10: aload_2
11: aload_3
12: invokeinterface #4324,  2         // InterfaceMethod java/util/function/Consumer.accept:(Ljava/lang/Object;)V
17: aload_3
18: areturn
```

## createBossBar(Lorg/bukkit/NamespacedKey;Ljava/lang/String;Lorg/bukkit/boss/BarColor;Lorg/bukkit/boss/BarStyle;[Lorg/bukkit/boss/BarFlag;)Lorg/bukkit/boss/KeyedBossBar;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedServer.getCustomBossEvents()Lnet/minecraft/server/bossevents/CustomBossEvents;` — 없음
  - `net/minecraft/server/bossevents/CustomBossEvents.create(Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/network/chat/Component;)Lnet/minecraft/server/bossevents/CustomBossEvent;` — 클래스 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #4185               // String NamespacedKey key cannot be null
12: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_3
16: ifnull        23
19: iconst_1
20: goto          24
23: iconst_0
24: ldc_w         #4187               // String BarColor key cannot be null
27: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
30: aload         4
32: ifnull        39
35: iconst_1
36: goto          40
39: iconst_0
40: ldc_w         #4189               // String BarStyle key cannot be null
43: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
46: aload_0
47: invokevirtual #565                // Method getServer:()Lnet/minecraft/server/dedicated/DedicatedServer;
50: invokevirtual #4193               // Method net/minecraft/server/dedicated/DedicatedServer.getCustomBossEvents:()Lnet/minecraft/server/bossevents/CustomBossEvents;
53: aload_1
54: invokestatic  #2932               // Method org/bukkit/craftbukkit/util/CraftNamespacedKey.toMinecraft:(Lorg/bukkit/NamespacedKey;)Lnet/minecraft/resources/ResourceLocation;
57: aload_2
58: iconst_1
59: invokestatic  #4196               // Method org/bukkit/craftbukkit/util/CraftChatMessage.fromString:(Ljava/lang/String;Z)[Lnet/minecraft/network/chat/Component;
62: iconst_0
63: aaload
64: invokevirtual #4201               // Method net/minecraft/server/bossevents/CustomBossEvents.create:(Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/network/chat/Component;)Lnet/minecraft/server/bossevents/CustomBossEvent;
67: astore        6
69: new           #4203               // class org/bukkit/craftbukkit/boss/CraftKeyedBossbar
72: dup
73: aload         6
75: invokespecial #4206               // Method org/bukkit/craftbukkit/boss/CraftKeyedBossbar."<init>":(Lnet/minecraft/server/bossevents/CustomBossEvent;)V
78: astore        7
80: aload         7
82: aload_3
83: invokevirtual #4210               // Method org/bukkit/craftbukkit/boss/CraftKeyedBossbar.setColor:(Lorg/bukkit/boss/BarColor;)V
86: aload         7
88: aload         4
90: invokevirtual #4214               // Method org/bukkit/craftbukkit/boss/CraftKeyedBossbar.setStyle:(Lorg/bukkit/boss/BarStyle;)V
93: aload         5
95: astore        8
97: aload         8
99: arraylength
100: istore        9
102: iconst_0
103: istore        10
105: iload         10
107: iload         9
109: if_icmpge     140
112: aload         8
114: iload         10
116: aaload
117: astore        11
119: aload         11
121: ifnonnull     127
124: goto          134
127: aload         7
129: aload         11
131: invokevirtual #4227               // Method org/bukkit/craftbukkit/boss/CraftKeyedBossbar.addFlag:(Lorg/bukkit/boss/BarFlag;)V
134: iinc          10, 1
137: goto          105
140: aload         7
142: areturn
```

## createCommandSender(Ljava/util/function/Consumer;)Lorg/bukkit/command/CommandSender;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: new           #3762               // class io/papermc/paper/commands/FeedbackForwardingSender
3: dup
4: aload_1
5: aload_0
6: invokespecial #3765               // Method io/papermc/paper/commands/FeedbackForwardingSender."<init>":(Ljava/util/function/Consumer;Lorg/bukkit/craftbukkit/CraftServer;)V
9: areturn
```

## createExplorerMap(Lorg/bukkit/World;Lorg/bukkit/Location;Lorg/bukkit/StructureType;)Lorg/bukkit/inventory/ItemStack;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: aload_2
3: aload_3
4: bipush        100
6: iconst_1
7: invokevirtual #3365               // Method createExplorerMap:(Lorg/bukkit/World;Lorg/bukkit/Location;Lorg/bukkit/StructureType;IZ)Lorg/bukkit/inventory/ItemStack;
10: areturn
```

## createExplorerMap(Lorg/bukkit/World;Lorg/bukkit/Location;Lorg/bukkit/StructureType;IZ)Lorg/bukkit/inventory/ItemStack;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/core/BlockPos.getX()I` — 구현
  - `net/minecraft/core/BlockPos.getZ()I` — 구현
  - `net/minecraft/world/item/MapItem.create(Lnet/minecraft/world/level/Level;IIBZZ)Lnet/minecraft/world/item/ItemStack;` — 없음
  - `net/minecraft/world/item/MapItem.renderBiomePreviewMap(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;)V` — 없음
  - `net/minecraft/world/item/MapItem.getSavedData(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/level/saveddata/maps/MapItemSavedData;` — 없음
  - `net/minecraft/world/level/saveddata/maps/MapItemSavedData.addTargetDecoration(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/BlockPos;Ljava/lang/String;Lnet/minecraft/core/Holder;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #3328               // String World cannot be null
12: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_3
16: ifnull        23
19: iconst_1
20: goto          24
23: iconst_0
24: ldc_w         #3369               // String StructureType cannot be null
27: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
30: aload_3
31: invokevirtual #3375               // Method org/bukkit/StructureType.getMapIcon:()Lorg/bukkit/map/MapCursor$Type;
34: ifnull        41
37: iconst_1
38: goto          42
41: iconst_0
42: ldc_w         #3377               // String Cannot create explorer maps for StructureType %s
45: aload_3
46: invokevirtual #3378               // Method org/bukkit/StructureType.getName:()Ljava/lang/String;
49: invokestatic  #1553               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;)V
52: aload_1
53: checkcast     #302                // class org/bukkit/craftbukkit/CraftWorld
56: invokevirtual #306                // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
59: astore        6
61: aload_1
62: aload_2
63: aload_3
64: iload         4
66: iload         5
68: invokeinterface #3382,  5         // InterfaceMethod org/bukkit/World.locateNearestStructure:(Lorg/bukkit/Location;Lorg/bukkit/StructureType;IZ)Lorg/bukkit/Location;
73: astore        7
75: aload         7
77: ifnonnull     97
80: new           #1720               // class java/lang/IllegalStateException
83: dup
84: aload_3
85: invokestatic  #991                // Method java/lang/String.valueOf:(Ljava/lang/Object;)Ljava/lang/String;
88: invokedynamic #3385,  0           // InvokeDynamic #38:makeConcatWithConstants:(Ljava/lang/String;)Ljava/lang/String;
93: invokespecial #1724               // Method java/lang/IllegalStateException."<init>":(Ljava/lang/String;)V
96: athrow
97: aload         7
99: invokestatic  #3391               // Method org/bukkit/craftbukkit/util/CraftLocation.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
102: astore        8
104: aload         6
106: aload         8
108: invokevirtual #3343               // Method net/minecraft/core/BlockPos.getX:()I
111: aload         8
113: invokevirtual #3346               // Method net/minecraft/core/BlockPos.getZ:()I
116: getstatic     #3394               // Field org/bukkit/map/MapView$Scale.NORMAL:Lorg/bukkit/map/MapView$Scale;
119: invokevirtual #3397               // Method org/bukkit/map/MapView$Scale.getValue:()B
122: iconst_1
123: iconst_1
124: invokestatic  #3400               // Method net/minecraft/world/item/MapItem.create:(Lnet/minecraft/world/level/Level;IIBZZ)Lnet/minecraft/world/item/ItemStack;
127: astore        9
129: aload         6
131: aload         9
133: invokestatic  #3404               // Method net/minecraft/world/item/MapItem.renderBiomePreviewMap:(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;)V
136: aload         9
138: aload         6
140: invokestatic  #3408               // Method net/minecraft/world/item/MapItem.getSavedData:(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/level/saveddata/maps/MapItemSavedData;
143: pop
144: aload         9
146: aload         8
148: ldc_w         #3410               // String +
151: aload_3
152: invokevirtual #3375               // Method org/bukkit/StructureType.getMapIcon:()Lorg/bukkit/map/MapCursor$Type;
155: invokestatic  #3414               // Method org/bukkit/craftbukkit/map/CraftMapCursor$CraftType.bukkitToMinecraftHolder:(Lorg/bukkit/map/MapCursor$Type;)Lnet/minecraft/core/Holder;
158: invokestatic  #3418               // Method net/minecraft/world/level/saveddata/maps/MapItemSavedData.addTargetDecoration:(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/BlockPos;Ljava/lang/String;Lnet/minecraft/core/Holder;)V
161: aload         9
163: invokestatic  #3065               // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asBukkitCopy:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/inventory/ItemStack;
166: areturn
```

## createExplorerMap(Lorg/bukkit/World;Lorg/bukkit/Location;Lorg/bukkit/generator/structure/StructureType;Lorg/bukkit/map/MapCursor$Type;IZ)Lorg/bukkit/inventory/ItemStack;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/core/BlockPos.<init>(III)V` — 구현
  - `net/minecraft/core/BlockPos.getX()I` — 구현
  - `net/minecraft/core/BlockPos.getZ()I` — 구현
  - `net/minecraft/world/item/MapItem.create(Lnet/minecraft/world/level/Level;IIBZZ)Lnet/minecraft/world/item/ItemStack;` — 없음
  - `net/minecraft/world/item/MapItem.renderBiomePreviewMap(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;)V` — 없음
  - `net/minecraft/world/item/MapItem.getSavedData(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/level/saveddata/maps/MapItemSavedData;` — 없음
  - `net/minecraft/world/level/saveddata/maps/MapItemSavedData.addTargetDecoration(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/BlockPos;Ljava/lang/String;Lnet/minecraft/core/Holder;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #3328               // String World cannot be null
12: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_2
16: ifnull        23
19: iconst_1
20: goto          24
23: iconst_0
24: ldc_w         #3425               // String Location cannot be null
27: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
30: aload_3
31: ifnull        38
34: iconst_1
35: goto          39
38: iconst_0
39: ldc_w         #3369               // String StructureType cannot be null
42: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
45: aload         4
47: ifnull        54
50: iconst_1
51: goto          55
54: iconst_0
55: ldc_w         #3427               // String mapIcon cannot be null
58: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
61: aload_1
62: checkcast     #302                // class org/bukkit/craftbukkit/CraftWorld
65: invokevirtual #306                // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
68: astore        7
70: aload_1
71: aload_2
72: aload_3
73: iload         5
75: iload         6
77: invokeinterface #3430,  5         // InterfaceMethod org/bukkit/World.locateNearestStructure:(Lorg/bukkit/Location;Lorg/bukkit/generator/structure/StructureType;IZ)Lorg/bukkit/util/StructureSearchResult;
82: astore        8
84: aload         8
86: ifnonnull     91
89: aconst_null
90: areturn
91: aload         8
93: invokeinterface #3436,  1         // InterfaceMethod org/bukkit/util/StructureSearchResult.getLocation:()Lorg/bukkit/Location;
98: astore        9
100: new           #3340               // class net/minecraft/core/BlockPos
103: dup
104: aload         9
106: invokevirtual #340                // Method org/bukkit/Location.getBlockX:()I
109: aload         9
111: invokevirtual #3439               // Method org/bukkit/Location.getBlockY:()I
114: aload         9
116: invokevirtual #343                // Method org/bukkit/Location.getBlockZ:()I
119: invokespecial #3442               // Method net/minecraft/core/BlockPos."<init>":(III)V
122: astore        10
124: aload         7
126: aload         10
128: invokevirtual #3343               // Method net/minecraft/core/BlockPos.getX:()I
131: aload         10
133: invokevirtual #3346               // Method net/minecraft/core/BlockPos.getZ:()I
136: getstatic     #3394               // Field org/bukkit/map/MapView$Scale.NORMAL:Lorg/bukkit/map/MapView$Scale;
139: invokevirtual #3397               // Method org/bukkit/map/MapView$Scale.getValue:()B
142: iconst_1
143: iconst_1
144: invokestatic  #3400               // Method net/minecraft/world/item/MapItem.create:(Lnet/minecraft/world/level/Level;IIBZZ)Lnet/minecraft/world/item/ItemStack;
147: astore        11
149: aload         7
151: aload         11
153: invokestatic  #3404               // Method net/minecraft/world/item/MapItem.renderBiomePreviewMap:(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;)V
156: aload         11
158: aload         7
160: invokestatic  #3408               // Method net/minecraft/world/item/MapItem.getSavedData:(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/level/saveddata/maps/MapItemSavedData;
163: pop
164: aload         11
166: aload         10
168: ldc_w         #3410               // String +
171: aload         4
173: invokestatic  #3414               // Method org/bukkit/craftbukkit/map/CraftMapCursor$CraftType.bukkitToMinecraftHolder:(Lorg/bukkit/map/MapCursor$Type;)Lnet/minecraft/core/Holder;
176: invokestatic  #3418               // Method net/minecraft/world/level/saveddata/maps/MapItemSavedData.addTargetDecoration:(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/BlockPos;Ljava/lang/String;Lnet/minecraft/core/Holder;)V
... (생략)
```

## createMap(Lorg/bukkit/World;)Lorg/bukkit/map/MapView;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: invokevirtual #4984               // Method createMap:(Lorg/bukkit/World;)Lorg/bukkit/craftbukkit/map/CraftMapView;
5: areturn
```

## createMerchant(Ljava/lang/String;)Lorg/bukkit/inventory/Merchant;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: new           #3897               // class org/bukkit/craftbukkit/inventory/CraftMerchantCustom
3: dup
4: aload_1
5: ifnonnull     17
8: getstatic     #3900               // Field org/bukkit/event/inventory/InventoryType.MERCHANT:Lorg/bukkit/event/inventory/InventoryType;
11: invokevirtual #3909               // Method org/bukkit/event/inventory/InventoryType.getDefaultTitle:()Ljava/lang/String;
14: goto          18
17: aload_1
18: invokespecial #3910               // Method org/bukkit/craftbukkit/inventory/CraftMerchantCustom."<init>":(Ljava/lang/String;)V
21: areturn
```

## createMerchant(Lnet/kyori/adventure/text/Component;)Lorg/bukkit/inventory/Merchant;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: new           #3897               // class org/bukkit/craftbukkit/inventory/CraftMerchantCustom
3: dup
4: aload_1
5: ifnonnull     17
8: getstatic     #3900               // Field org/bukkit/event/inventory/InventoryType.MERCHANT:Lorg/bukkit/event/inventory/InventoryType;
11: invokevirtual #3903               // Method org/bukkit/event/inventory/InventoryType.defaultTitle:()Lnet/kyori/adventure/text/Component;
14: goto          18
17: aload_1
18: invokespecial #3905               // Method org/bukkit/craftbukkit/inventory/CraftMerchantCustom."<init>":(Lnet/kyori/adventure/text/Component;)V
21: areturn
```

## createWorldBorder()Lorg/bukkit/WorldBorder;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/border/WorldBorder.<init>()V` — 구현

```
0: new           #2784               // class org/bukkit/craftbukkit/CraftWorldBorder
3: dup
4: new           #2786               // class net/minecraft/world/level/border/WorldBorder
7: dup
8: invokespecial #2787               // Method net/minecraft/world/level/border/WorldBorder."<init>":()V
11: invokespecial #2790               // Method org/bukkit/craftbukkit/CraftWorldBorder."<init>":(Lnet/minecraft/world/level/border/WorldBorder;)V
14: areturn
```

## getAdvancement(Lorg/bukkit/NamespacedKey;)Lorg/bukkit/advancement/Advancement;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedServer.getAdvancements()Lnet/minecraft/server/ServerAdvancementManager;` — 없음
  - `net/minecraft/server/ServerAdvancementManager.get(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/advancements/AdvancementHolder;` — 클래스 없음
  - `net/minecraft/advancements/AdvancementHolder.toBukkit()Lorg/bukkit/advancement/Advancement;` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #4185               // String NamespacedKey key cannot be null
12: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: getfield      #510                // Field console:Lnet/minecraft/server/dedicated/DedicatedServer;
19: invokevirtual #4285               // Method net/minecraft/server/dedicated/DedicatedServer.getAdvancements:()Lnet/minecraft/server/ServerAdvancementManager;
22: aload_1
23: invokestatic  #2932               // Method org/bukkit/craftbukkit/util/CraftNamespacedKey.toMinecraft:(Lorg/bukkit/NamespacedKey;)Lnet/minecraft/resources/ResourceLocation;
26: invokevirtual #4290               // Method net/minecraft/server/ServerAdvancementManager.get:(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/advancements/AdvancementHolder;
29: astore_2
30: aload_2
31: ifnonnull     38
34: aconst_null
35: goto          42
38: aload_2
39: invokevirtual #4295               // Method net/minecraft/advancements/AdvancementHolder.toBukkit:()Lorg/bukkit/advancement/Advancement;
42: areturn
```

## getAverageTickTime()D

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/MinecraftServer$TickTimes.getAverage()D` — 클래스 없음

```
0: aload_0
1: invokevirtual #565                // Method getServer:()Lnet/minecraft/server/dedicated/DedicatedServer;
4: getfield      #4621               // Field net/minecraft/server/MinecraftServer.tickTimes5s:Lnet/minecraft/server/MinecraftServer$TickTimes;
7: invokevirtual #4629               // Method net/minecraft/server/MinecraftServer$TickTimes.getAverage:()D
10: dreturn
```

## getBanList(Lio/papermc/paper/ban/BanListType;)Lorg/bukkit/BanList;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedPlayerList.getIpBans()Lnet/minecraft/server/players/IpBanList;` — 없음
  - `net/minecraft/server/dedicated/DedicatedPlayerList.getBans()Lnet/minecraft/server/players/UserBanList;` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #3672               // String BanList.BanType cannot be null
12: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: getstatic     #3677               // Field io/papermc/paper/ban/BanListType.IP:Lio/papermc/paper/ban/BanListType;
19: if_acmpne     37
22: new           #3633               // class org/bukkit/craftbukkit/ban/CraftIpBanList
25: dup
26: aload_0
27: getfield      #514                // Field playerList:Lnet/minecraft/server/dedicated/DedicatedPlayerList;
30: invokevirtual #1765               // Method net/minecraft/server/dedicated/DedicatedPlayerList.getIpBans:()Lnet/minecraft/server/players/IpBanList;
33: invokespecial #3663               // Method org/bukkit/craftbukkit/ban/CraftIpBanList."<init>":(Lnet/minecraft/server/players/IpBanList;)V
36: areturn
37: aload_1
38: getstatic     #3680               // Field io/papermc/paper/ban/BanListType.PROFILE:Lio/papermc/paper/ban/BanListType;
41: if_acmpne     59
44: new           #3665               // class org/bukkit/craftbukkit/ban/CraftProfileBanList
47: dup
48: aload_0
49: getfield      #514                // Field playerList:Lnet/minecraft/server/dedicated/DedicatedPlayerList;
52: invokevirtual #1778               // Method net/minecraft/server/dedicated/DedicatedPlayerList.getBans:()Lnet/minecraft/server/players/UserBanList;
55: invokespecial #3668               // Method org/bukkit/craftbukkit/ban/CraftProfileBanList."<init>":(Lnet/minecraft/server/players/UserBanList;)V
58: areturn
59: new           #2047               // class java/lang/IllegalArgumentException
62: dup
63: aload_1
64: invokestatic  #991                // Method java/lang/String.valueOf:(Ljava/lang/Object;)Ljava/lang/String;
67: invokedynamic #3683,  0           // InvokeDynamic #41:makeConcatWithConstants:(Ljava/lang/String;)Ljava/lang/String;
72: invokespecial #2174               // Method java/lang/IllegalArgumentException."<init>":(Ljava/lang/String;)V
75: athrow
```

## getBanList(Lorg/bukkit/BanList$Type;)Lorg/bukkit/BanList;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedPlayerList.getIpBans()Lnet/minecraft/server/players/IpBanList;` — 없음
  - `net/minecraft/server/dedicated/DedicatedPlayerList.getBans()Lnet/minecraft/server/players/UserBanList;` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #3653               // String BanList.Type cannot be null
12: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: getstatic     #3656               // Field org/bukkit/craftbukkit/CraftServer$6.$SwitchMap$org$bukkit$BanList$Type:[I
18: aload_1
19: invokevirtual #3657               // Method org/bukkit/BanList$Type.ordinal:()I
22: iaload
23: tableswitch   { // 1 to 3
1: 58
2: 78
3: 78
48: new           #3659               // class java/lang/MatchException
51: dup
52: aconst_null
53: aconst_null
54: invokespecial #3660               // Method java/lang/MatchException."<init>":(Ljava/lang/String;Ljava/lang/Throwable;)V
57: athrow
58: new           #3633               // class org/bukkit/craftbukkit/ban/CraftIpBanList
61: dup
62: aload_0
63: getfield      #514                // Field playerList:Lnet/minecraft/server/dedicated/DedicatedPlayerList;
66: invokevirtual #1765               // Method net/minecraft/server/dedicated/DedicatedPlayerList.getIpBans:()Lnet/minecraft/server/players/IpBanList;
69: invokespecial #3663               // Method org/bukkit/craftbukkit/ban/CraftIpBanList."<init>":(Lnet/minecraft/server/players/IpBanList;)V
72: checkcast     #141                // class org/bukkit/BanList
75: goto          95
78: new           #3665               // class org/bukkit/craftbukkit/ban/CraftProfileBanList
81: dup
82: aload_0
83: getfield      #514                // Field playerList:Lnet/minecraft/server/dedicated/DedicatedPlayerList;
86: invokevirtual #1778               // Method net/minecraft/server/dedicated/DedicatedPlayerList.getBans:()Lnet/minecraft/server/players/UserBanList;
89: invokespecial #3668               // Method org/bukkit/craftbukkit/ban/CraftProfileBanList."<init>":(Lnet/minecraft/server/players/UserBanList;)V
92: checkcast     #141                // class org/bukkit/BanList
95: areturn
```

## getBannedPlayers()Ljava/util/Set;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedPlayerList.getBans()Lnet/minecraft/server/players/UserBanList;` — 없음
  - `net/minecraft/server/players/UserBanList.getEntries()Ljava/util/Collection;` — 클래스 없음
  - `net/minecraft/server/players/UserBanListEntry.getUser()Ljava/lang/Object;` — 클래스 없음

```
0: new           #3459               // class java/util/HashSet
3: dup
4: invokespecial #3460               // Method java/util/HashSet."<init>":()V
7: astore_1
8: aload_0
9: getfield      #514                // Field playerList:Lnet/minecraft/server/dedicated/DedicatedPlayerList;
12: invokevirtual #1778               // Method net/minecraft/server/dedicated/DedicatedPlayerList.getBans:()Lnet/minecraft/server/players/UserBanList;
15: invokevirtual #3644               // Method net/minecraft/server/players/UserBanList.getEntries:()Ljava/util/Collection;
18: invokeinterface #2743,  1         // InterfaceMethod java/util/Collection.iterator:()Ljava/util/Iterator;
23: astore_2
24: aload_2
25: invokeinterface #757,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
30: ifeq          64
33: aload_2
34: invokeinterface #761,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
39: checkcast     #3646               // class net/minecraft/server/players/UserBanListEntry
42: astore_3
43: aload_1
44: aload_0
45: aload_3
46: invokevirtual #3647               // Method net/minecraft/server/players/UserBanListEntry.getUser:()Ljava/lang/Object;
49: checkcast     #3516               // class com/mojang/authlib/GameProfile
52: invokevirtual #3549               // Method getOfflinePlayer:(Lcom/mojang/authlib/GameProfile;)Lorg/bukkit/OfflinePlayer;
55: invokeinterface #3472,  2         // InterfaceMethod java/util/Set.add:(Ljava/lang/Object;)Z
60: pop
61: goto          24
64: aload_1
65: areturn
```

## getBossBar(Lorg/bukkit/NamespacedKey;)Lorg/bukkit/boss/KeyedBossBar;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedServer.getCustomBossEvents()Lnet/minecraft/server/bossevents/CustomBossEvents;` — 없음
  - `net/minecraft/server/bossevents/CustomBossEvents.get(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/server/bossevents/CustomBossEvent;` — 클래스 없음
  - `net/minecraft/server/bossevents/CustomBossEvent.getBukkitEntity()Lorg/bukkit/boss/KeyedBossBar;` — 클래스 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #4254               // String key
12: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: invokevirtual #565                // Method getServer:()Lnet/minecraft/server/dedicated/DedicatedServer;
19: invokevirtual #4193               // Method net/minecraft/server/dedicated/DedicatedServer.getCustomBossEvents:()Lnet/minecraft/server/bossevents/CustomBossEvents;
22: aload_1
23: invokestatic  #2932               // Method org/bukkit/craftbukkit/util/CraftNamespacedKey.toMinecraft:(Lorg/bukkit/NamespacedKey;)Lnet/minecraft/resources/ResourceLocation;
26: invokevirtual #4257               // Method net/minecraft/server/bossevents/CustomBossEvents.get:(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/server/bossevents/CustomBossEvent;
29: astore_2
30: aload_2
31: ifnonnull     38
34: aconst_null
35: goto          42
38: aload_2
39: invokevirtual #4260               // Method net/minecraft/server/bossevents/CustomBossEvent.getBukkitEntity:()Lorg/bukkit/boss/KeyedBossBar;
42: areturn
```

## getBossBars()Ljava/util/Iterator;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedServer.getCustomBossEvents()Lnet/minecraft/server/bossevents/CustomBossEvents;` — 없음
  - `net/minecraft/server/bossevents/CustomBossEvents.getEvents()Ljava/util/Collection;` — 클래스 없음

```
0: aload_0
1: invokevirtual #565                // Method getServer:()Lnet/minecraft/server/dedicated/DedicatedServer;
4: invokevirtual #4193               // Method net/minecraft/server/dedicated/DedicatedServer.getCustomBossEvents:()Lnet/minecraft/server/bossevents/CustomBossEvents;
7: invokevirtual #4241               // Method net/minecraft/server/bossevents/CustomBossEvents.getEvents:()Ljava/util/Collection;
10: invokeinterface #2743,  1         // InterfaceMethod java/util/Collection.iterator:()Ljava/util/Iterator;
15: new           #15                 // class org/bukkit/craftbukkit/CraftServer$3
18: dup
19: aload_0
20: invokespecial #4242               // Method org/bukkit/craftbukkit/CraftServer$3."<init>":(Lorg/bukkit/craftbukkit/CraftServer;)V
23: invokestatic  #4247               // Method com/google/common/collect/Iterators.transform:(Ljava/util/Iterator;Lcom/google/common/base/Function;)Ljava/util/Iterator;
26: invokestatic  #4251               // Method com/google/common/collect/Iterators.unmodifiableIterator:(Ljava/util/Iterator;)Lcom/google/common/collect/UnmodifiableIterator;
29: areturn
```

## getCommandAliases()Ljava/util/Map;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #731                // Field commandsConfiguration:Lorg/bukkit/configuration/file/YamlConfiguration;
4: ldc_w         #701                // String aliases
7: invokevirtual #709                // Method org/bukkit/configuration/file/YamlConfiguration.getConfigurationSection:(Ljava/lang/String;)Lorg/bukkit/configuration/ConfigurationSection;
10: astore_1
11: new           #418                // class java/util/LinkedHashMap
14: dup
15: invokespecial #419                // Method java/util/LinkedHashMap."<init>":()V
18: astore_2
19: aload_1
20: ifnull        125
23: aload_1
24: iconst_0
25: invokeinterface #746,  2          // InterfaceMethod org/bukkit/configuration/ConfigurationSection.getKeys:(Z)Ljava/util/Set;
30: invokeinterface #752,  1          // InterfaceMethod java/util/Set.iterator:()Ljava/util/Iterator;
35: astore_3
36: aload_3
37: invokeinterface #757,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
42: ifeq          125
45: aload_3
46: invokeinterface #761,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
51: checkcast     #763                // class java/lang/String
54: astore        4
56: aload_1
57: aload         4
59: invokeinterface #769,  2          // InterfaceMethod org/bukkit/configuration/ConfigurationSection.isList:(Ljava/lang/String;)Z
64: ifeq          80
67: aload_1
68: aload         4
70: invokeinterface #773,  2          // InterfaceMethod org/bukkit/configuration/ConfigurationSection.getStringList:(Ljava/lang/String;)Ljava/util/List;
75: astore        5
77: goto          93
80: aload_1
81: aload         4
83: invokeinterface #795,  2          // InterfaceMethod org/bukkit/configuration/ConfigurationSection.getString:(Ljava/lang/String;)Ljava/lang/String;
88: invokestatic  #3189               // Method com/google/common/collect/ImmutableList.of:(Ljava/lang/Object;)Lcom/google/common/collect/ImmutableList;
91: astore        5
93: aload_2
94: aload         4
96: aload         5
98: aload         5
100: invokeinterface #1889,  1         // InterfaceMethod java/util/List.size:()I
105: anewarray     #763                // class java/lang/String
108: invokeinterface #3193,  2         // InterfaceMethod java/util/List.toArray:([Ljava/lang/Object;)[Ljava/lang/Object;
113: checkcast     #1674               // class "[Ljava/lang/String;"
116: invokeinterface #2780,  3         // InterfaceMethod java/util/Map.put:(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
121: pop
122: goto          36
125: aload_2
126: areturn
```

## getConnectionThrottle()J

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: getstatic     #1503               // Field org/spigotmc/SpigotConfig.bungee:Z
3: ifne          21
6: invokestatic  #1076               // Method io/papermc/paper/configuration/GlobalConfiguration.get:()Lio/papermc/paper/configuration/GlobalConfiguration;
9: getfield      #1507               // Field io/papermc/paper/configuration/GlobalConfiguration.proxies:Lio/papermc/paper/configuration/GlobalConfiguration$Proxies;
12: getfield      #1511               // Field io/papermc/paper/configuration/GlobalConfiguration$Proxies.velocity:Lio/papermc/paper/configuration/GlobalConfiguration$Proxies$Velocity;
15: getfield      #1514               // Field io/papermc/paper/configuration/GlobalConfiguration$Proxies$Velocity.enabled:Z
18: ifeq          25
21: ldc2_w        #1515               // long -1l
24: lreturn
25: aload_0
26: getfield      #653                // Field configuration:Lorg/bukkit/configuration/file/YamlConfiguration;
29: ldc_w         #1518               // String settings.connection-throttle
32: invokevirtual #817                // Method org/bukkit/configuration/file/YamlConfiguration.getInt:(Ljava/lang/String;)I
35: i2l
36: lreturn
```

## getCraftingRecipe([Lorg/bukkit/inventory/ItemStack;Lorg/bukkit/World;)Lorg/bukkit/inventory/Recipe;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: aload_0
3: invokevirtual #2967               // Method createInventoryCrafting:()Lnet/minecraft/world/inventory/CraftingContainer;
6: aload_2
7: checkcast     #302                // class org/bukkit/craftbukkit/CraftWorld
10: invokevirtual #2971               // Method getNMSRecipe:([Lorg/bukkit/inventory/ItemStack;Lnet/minecraft/world/inventory/CraftingContainer;Lorg/bukkit/craftbukkit/CraftWorld;)Ljava/util/Optional;
13: invokedynamic #2948,  0           // InvokeDynamic #28:apply:()Ljava/util/function/Function;
18: invokevirtual #1426               // Method java/util/Optional.map:(Ljava/util/function/Function;)Ljava/util/Optional;
21: aconst_null
22: invokevirtual #1429               // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
25: checkcast     #2897               // class org/bukkit/inventory/Recipe
28: areturn
```

## getDataPackManager()Lorg/bukkit/packs/DataPackManager;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #574                // Field dataPackManager:Lorg/bukkit/craftbukkit/packs/CraftDataPackManager;
4: areturn
```

## getEntityFactory()Lorg/bukkit/entity/EntityFactory;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #4978               // Method getEntityFactory:()Lorg/bukkit/craftbukkit/entity/CraftEntityFactory;
4: areturn
```

## getIPBans()Ljava/util/Set;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedPlayerList.getIpBans()Lnet/minecraft/server/players/IpBanList;` — 없음
  - `net/minecraft/server/players/IpBanList.getEntries()Ljava/util/Collection;` — 클래스 없음

```
0: aload_0
1: getfield      #514                // Field playerList:Lnet/minecraft/server/dedicated/DedicatedPlayerList;
4: invokevirtual #1765               // Method net/minecraft/server/dedicated/DedicatedPlayerList.getIpBans:()Lnet/minecraft/server/players/IpBanList;
7: invokevirtual #3581               // Method net/minecraft/server/players/IpBanList.getEntries:()Ljava/util/Collection;
10: invokeinterface #3584,  1         // InterfaceMethod java/util/Collection.stream:()Ljava/util/stream/Stream;
15: invokedynamic #3593,  0           // InvokeDynamic #40:apply:()Ljava/util/function/Function;
20: invokeinterface #3598,  2         // InterfaceMethod java/util/stream/Stream.map:(Ljava/util/function/Function;)Ljava/util/stream/Stream;
25: invokestatic  #3604               // Method java/util/stream/Collectors.toSet:()Ljava/util/stream/Collector;
28: invokeinterface #3608,  2         // InterfaceMethod java/util/stream/Stream.collect:(Ljava/util/stream/Collector;)Ljava/lang/Object;
33: checkcast     #748                // class java/util/Set
36: areturn
```

## getLootTable(Lorg/bukkit/NamespacedKey;)Lorg/bukkit/loot/LootTable;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedServer.reloadableRegistries()Lnet/minecraft/server/ReloadableServerRegistries$Holder;` — 없음
  - `net/minecraft/server/ReloadableServerRegistries$Holder.lookup()Lnet/minecraft/core/HolderGetter$Provider;` — 클래스 없음
  - `net/minecraft/core/HolderGetter$Provider.lookup(Lnet/minecraft/resources/ResourceKey;)Ljava/util/Optional;` — 구현

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #4185               // String NamespacedKey key cannot be null
12: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: invokevirtual #565                // Method getServer:()Lnet/minecraft/server/dedicated/DedicatedServer;
19: invokevirtual #4515               // Method net/minecraft/server/dedicated/DedicatedServer.reloadableRegistries:()Lnet/minecraft/server/ReloadableServerRegistries$Holder;
22: astore_2
23: aload_2
24: invokevirtual #4519               // Method net/minecraft/server/ReloadableServerRegistries$Holder.lookup:()Lnet/minecraft/core/HolderGetter$Provider;
27: getstatic     #4522               // Field net/minecraft/core/registries/Registries.LOOT_TABLE:Lnet/minecraft/resources/ResourceKey;
30: invokeinterface #4525,  2         // InterfaceMethod net/minecraft/core/HolderGetter$Provider.lookup:(Lnet/minecraft/resources/ResourceKey;)Ljava/util/Optional;
35: aload_1
36: invokedynamic #4535,  0           // InvokeDynamic #51:apply:(Lorg/bukkit/NamespacedKey;)Ljava/util/function/Function;
41: invokevirtual #4538               // Method java/util/Optional.flatMap:(Ljava/util/function/Function;)Ljava/util/Optional;
44: aload_1
45: invokedynamic #4546,  0           // InvokeDynamic #52:apply:(Lorg/bukkit/NamespacedKey;)Ljava/util/function/Function;
50: invokevirtual #1426               // Method java/util/Optional.map:(Ljava/util/function/Function;)Ljava/util/Optional;
53: aconst_null
54: invokevirtual #1429               // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
57: checkcast     #4548               // class org/bukkit/loot/LootTable
60: areturn
```

## getMap(I)Lorg/bukkit/map/MapView;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: iload_1
2: invokevirtual #4987               // Method getMap:(I)Lorg/bukkit/craftbukkit/map/CraftMapView;
5: areturn
```

## getMobGoals()Lcom/destroystokyo/paper/entity/ai/MobGoals;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #508                // Field mobGoals:Lcom/destroystokyo/paper/entity/ai/MobGoals;
4: areturn
```

## getOfflinePlayerIfCached(Ljava/lang/String;)Lorg/bukkit/OfflinePlayer;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedServer.getProfileCache()Lnet/minecraft/server/players/GameProfileCache;` — 없음
  - `net/minecraft/server/players/GameProfileCache.getProfileIfCached(Ljava/lang/String;)Lcom/mojang/authlib/GameProfile;` — 클래스 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #3554               // String Name cannot be null
12: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: invokevirtual #2341               // Method java/lang/String.isEmpty:()Z
19: ifne          26
22: iconst_1
23: goto          27
26: iconst_0
27: ldc_w         #3556               // String Name cannot be empty
30: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
33: aload_0
34: aload_1
35: invokevirtual #1233               // Method getPlayerExact:(Ljava/lang/String;)Lorg/bukkit/entity/Player;
38: astore_2
39: aload_2
40: ifnonnull     68
43: aload_0
44: getfield      #510                // Field console:Lnet/minecraft/server/dedicated/DedicatedServer;
47: invokevirtual #3509               // Method net/minecraft/server/dedicated/DedicatedServer.getProfileCache:()Lnet/minecraft/server/players/GameProfileCache;
50: aload_1
51: invokevirtual #3560               // Method net/minecraft/server/players/GameProfileCache.getProfileIfCached:(Ljava/lang/String;)Lcom/mojang/authlib/GameProfile;
54: astore_3
55: aload_3
56: ifnull        65
59: aload_0
60: aload_3
61: invokevirtual #3549               // Method getOfflinePlayer:(Lcom/mojang/authlib/GameProfile;)Lorg/bukkit/OfflinePlayer;
64: astore_2
65: goto          84
68: aload_0
69: getfield      #449                // Field offlinePlayers:Ljava/util/Map;
72: aload_2
73: invokeinterface #3550,  1         // InterfaceMethod org/bukkit/OfflinePlayer.getUniqueId:()Ljava/util/UUID;
78: invokeinterface #2731,  2         // InterfaceMethod java/util/Map.remove:(Ljava/lang/Object;)Ljava/lang/Object;
83: pop
84: aload_2
85: areturn
```

## getPlayerUniqueId(Ljava/lang/String;)Ljava/util/UUID;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedServer.getProfileCache()Lnet/minecraft/server/players/GameProfileCache;` — 없음
  - `net/minecraft/server/players/GameProfileCache.get(Ljava/lang/String;)Ljava/util/Optional;` — 클래스 없음

```
0: aload_1
1: invokestatic  #3499               // Method org/bukkit/Bukkit.getPlayerExact:(Ljava/lang/String;)Lorg/bukkit/entity/Player;
4: astore_2
5: aload_2
6: ifnull        16
9: aload_2
10: invokeinterface #3502,  1         // InterfaceMethod org/bukkit/entity/Player.getUniqueId:()Ljava/util/UUID;
15: areturn
16: invokestatic  #1076               // Method io/papermc/paper/configuration/GlobalConfiguration.get:()Lio/papermc/paper/configuration/GlobalConfiguration;
19: getfield      #1507               // Field io/papermc/paper/configuration/GlobalConfiguration.proxies:Lio/papermc/paper/configuration/GlobalConfiguration$Proxies;
22: invokevirtual #3505               // Method io/papermc/paper/configuration/GlobalConfiguration$Proxies.isProxyOnlineMode:()Z
25: ifeq          50
28: aload_0
29: getfield      #510                // Field console:Lnet/minecraft/server/dedicated/DedicatedServer;
32: invokevirtual #3509               // Method net/minecraft/server/dedicated/DedicatedServer.getProfileCache:()Lnet/minecraft/server/players/GameProfileCache;
35: aload_1
36: invokevirtual #3514               // Method net/minecraft/server/players/GameProfileCache.get:(Ljava/lang/String;)Ljava/util/Optional;
39: aconst_null
40: invokevirtual #1429               // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
43: checkcast     #3516               // class com/mojang/authlib/GameProfile
46: astore_3
47: goto          74
50: new           #3516               // class com/mojang/authlib/GameProfile
53: dup
54: aload_1
55: invokedynamic #3519,  0           // InvokeDynamic #39:makeConcatWithConstants:(Ljava/lang/String;)Ljava/lang/String;
60: getstatic     #689                // Field com/google/common/base/Charsets.UTF_8:Ljava/nio/charset/Charset;
63: invokevirtual #3523               // Method java/lang/String.getBytes:(Ljava/nio/charset/Charset;)[B
66: invokestatic  #3527               // Method java/util/UUID.nameUUIDFromBytes:([B)Ljava/util/UUID;
69: aload_1
70: invokespecial #3530               // Method com/mojang/authlib/GameProfile."<init>":(Ljava/util/UUID;Ljava/lang/String;)V
73: astore_3
74: aload_3
75: ifnull        85
78: aload_3
79: invokevirtual #3533               // Method com/mojang/authlib/GameProfile.getId:()Ljava/util/UUID;
82: goto          86
85: aconst_null
86: areturn
```

## getPotionBrewer()Lorg/bukkit/potion/PotionBrewer;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #4959               // Method getPotionBrewer:()Lio/papermc/paper/potion/PaperPotionBrewer;
4: areturn
```

## getRecipe(Lorg/bukkit/NamespacedKey;)Lorg/bukkit/inventory/Recipe;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedServer.getRecipeManager()Lnet/minecraft/world/item/crafting/RecipeManager;` — 없음
  - `net/minecraft/world/item/crafting/RecipeManager.byKey(Lnet/minecraft/resources/ResourceLocation;)Ljava/util/Optional;` — 클래스 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #2922               // String NamespacedKey recipeKey cannot be null
12: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: invokevirtual #565                // Method getServer:()Lnet/minecraft/server/dedicated/DedicatedServer;
19: invokevirtual #2926               // Method net/minecraft/server/dedicated/DedicatedServer.getRecipeManager:()Lnet/minecraft/world/item/crafting/RecipeManager;
22: aload_1
23: invokestatic  #2932               // Method org/bukkit/craftbukkit/util/CraftNamespacedKey.toMinecraft:(Lorg/bukkit/NamespacedKey;)Lnet/minecraft/resources/ResourceLocation;
26: invokevirtual #2938               // Method net/minecraft/world/item/crafting/RecipeManager.byKey:(Lnet/minecraft/resources/ResourceLocation;)Ljava/util/Optional;
29: invokedynamic #2948,  0           // InvokeDynamic #28:apply:()Ljava/util/function/Function;
34: invokevirtual #1426               // Method java/util/Optional.map:(Ljava/util/function/Function;)Ljava/util/Optional;
37: aconst_null
38: invokevirtual #1429               // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
41: checkcast     #2897               // class org/bukkit/inventory/Recipe
44: areturn
```

## getRecipesFor(Lorg/bukkit/inventory/ItemStack;)Ljava/util/List;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #2892               // String ItemStack cannot be null
12: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: new           #765                // class java/util/ArrayList
18: dup
19: invokespecial #766                // Method java/util/ArrayList."<init>":()V
22: astore_2
23: aload_0
24: invokevirtual #2895               // Method recipeIterator:()Ljava/util/Iterator;
27: astore_3
28: aload_3
29: invokeinterface #757,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
34: ifeq          104
37: aload_3
38: invokeinterface #761,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
43: checkcast     #2897               // class org/bukkit/inventory/Recipe
46: astore        4
48: aload         4
50: invokeinterface #2901,  1         // InterfaceMethod org/bukkit/inventory/Recipe.getResult:()Lorg/bukkit/inventory/ItemStack;
55: astore        5
57: aload         5
59: invokevirtual #2907               // Method org/bukkit/inventory/ItemStack.getType:()Lorg/bukkit/Material;
62: aload_1
63: invokevirtual #2907               // Method org/bukkit/inventory/ItemStack.getType:()Lorg/bukkit/Material;
66: if_acmpeq     72
69: goto          28
72: aload_1
73: invokevirtual #2911               // Method org/bukkit/inventory/ItemStack.getDurability:()S
76: iconst_m1
77: if_icmpeq     92
80: aload_1
81: invokevirtual #2911               // Method org/bukkit/inventory/ItemStack.getDurability:()S
84: aload         5
86: invokevirtual #2911               // Method org/bukkit/inventory/ItemStack.getDurability:()S
89: if_icmpne     101
92: aload_2
93: aload         4
95: invokeinterface #1054,  2         // InterfaceMethod java/util/List.add:(Ljava/lang/Object;)Z
100: pop
101: goto          28
104: aload_2
105: areturn
```

## getServerIcon()Lorg/bukkit/util/CachedServerIcon;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #4972               // Method getServerIcon:()Lorg/bukkit/craftbukkit/util/CraftIconCache;
4: areturn
```

## getServerLinks()Lorg/bukkit/ServerLinks;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #592                // Field serverLinks:Lorg/bukkit/craftbukkit/CraftServerLinks;
4: areturn
```

## getServerResourcePack()Lorg/bukkit/packs/ResourcePack;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedServer.getServerResourcePack()Ljava/util/Optional;` — 없음

```
0: aload_0
1: invokevirtual #565                // Method getServer:()Lnet/minecraft/server/dedicated/DedicatedServer;
4: invokevirtual #1407               // Method net/minecraft/server/dedicated/DedicatedServer.getServerResourcePack:()Ljava/util/Optional;
7: invokedynamic #1420,  0           // InvokeDynamic #6:apply:()Ljava/util/function/Function;
12: invokevirtual #1426               // Method java/util/Optional.map:(Ljava/util/function/Function;)Ljava/util/Optional;
15: aconst_null
16: invokevirtual #1429               // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
19: checkcast     #1431               // class org/bukkit/packs/ResourcePack
22: areturn
```

## getServerTickManager()Lorg/bukkit/ServerTickManager;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #585                // Field serverTickManager:Lorg/bukkit/craftbukkit/CraftServerTickManager;
4: areturn
```

## getShutdownMessage()Ljava/lang/String;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #653                // Field configuration:Lorg/bukkit/configuration/file/YamlConfiguration;
4: ldc_w         #3222               // String settings.shutdown-message
7: invokevirtual #823                // Method org/bukkit/configuration/file/YamlConfiguration.getString:(Ljava/lang/String;)Ljava/lang/String;
10: areturn
```

## getSpawnLimit(Lorg/bukkit/entity/SpawnCategory;)I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1548               // String SpawnCategory cannot be null
12: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: invokestatic  #963                // Method org/bukkit/craftbukkit/util/CraftSpawnCategory.isValidForLimits:(Lorg/bukkit/entity/SpawnCategory;)Z
19: aload_1
20: invokestatic  #991                // Method java/lang/String.valueOf:(Ljava/lang/Object;)Ljava/lang/String;
23: invokedynamic #3929,  0           // InvokeDynamic #43:makeConcatWithConstants:(Ljava/lang/String;)Ljava/lang/String;
28: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
31: aload_0
32: aload_1
33: invokevirtual #3932               // Method getSpawnLimitUnsafe:(Lorg/bukkit/entity/SpawnCategory;)I
36: ireturn
```

## getStructureManager()Lorg/bukkit/structure/StructureManager;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #559                // Field structureManager:Lorg/bukkit/structure/StructureManager;
4: areturn
```

## getTickTimes()[J

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/MinecraftServer$TickTimes.getTimes()[J` — 클래스 없음

```
0: aload_0
1: invokevirtual #565                // Method getServer:()Lnet/minecraft/server/dedicated/DedicatedServer;
4: getfield      #4621               // Field net/minecraft/server/MinecraftServer.tickTimes5s:Lnet/minecraft/server/MinecraftServer$TickTimes;
7: invokevirtual #4624               // Method net/minecraft/server/MinecraftServer$TickTimes.getTimes:()[J
10: areturn
```

## getTicksPerSpawns(Lorg/bukkit/entity/SpawnCategory;)I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1548               // String SpawnCategory cannot be null
12: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: invokestatic  #963                // Method org/bukkit/craftbukkit/util/CraftSpawnCategory.isValidForLimits:(Lorg/bukkit/entity/SpawnCategory;)Z
19: ldc_w         #1550               // String SpawnCategory.%s are not supported
22: aload_1
23: invokestatic  #1553               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;)V
26: aload_0
27: getfield      #653                // Field configuration:Lorg/bukkit/configuration/file/YamlConfiguration;
30: aload_1
31: invokestatic  #1556               // Method org/bukkit/craftbukkit/util/CraftSpawnCategory.getConfigNameTicksPerSpawn:(Lorg/bukkit/entity/SpawnCategory;)Ljava/lang/String;
34: invokevirtual #817                // Method org/bukkit/configuration/file/YamlConfiguration.getInt:(Ljava/lang/String;)I
37: ireturn
```

## getUpdateFolder()Ljava/lang/String;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #653                // Field configuration:Lorg/bukkit/configuration/file/YamlConfiguration;
4: ldc_w         #1487               // String settings.update-folder
7: ldc_w         #1489               // String update
10: invokevirtual #1491               // Method org/bukkit/configuration/file/YamlConfiguration.getString:(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
13: areturn
```

## getUpdateFolderFile()Ljava/io/File;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: new           #725                // class java/io/File
3: dup
4: aload_0
5: getfield      #510                // Field console:Lnet/minecraft/server/dedicated/DedicatedServer;
8: getfield      #939                // Field net/minecraft/server/MinecraftServer.options:Ljoptsimple/OptionSet;
11: ldc_w         #1493               // String plugins
14: invokevirtual #947                // Method joptsimple/OptionSet.valueOf:(Ljava/lang/String;)Ljava/lang/Object;
17: checkcast     #725                // class java/io/File
20: aload_0
21: getfield      #653                // Field configuration:Lorg/bukkit/configuration/file/YamlConfiguration;
24: ldc_w         #1487               // String settings.update-folder
27: ldc_w         #1489               // String update
30: invokevirtual #1491               // Method org/bukkit/configuration/file/YamlConfiguration.getString:(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
33: invokespecial #1496               // Method java/io/File."<init>":(Ljava/io/File;Ljava/lang/String;)V
36: areturn
```

## getWhitelistedPlayers()Ljava/util/Set;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedPlayerList.getWhiteList()Lnet/minecraft/server/players/UserWhiteList;` — 없음
  - `net/minecraft/server/players/UserWhiteList.getEntries()Ljava/util/Collection;` — 클래스 없음
  - `net/minecraft/server/players/UserWhiteListEntry.getUser()Ljava/lang/Object;` — 클래스 없음

```
0: new           #3702               // class java/util/LinkedHashSet
3: dup
4: invokespecial #3703               // Method java/util/LinkedHashSet."<init>":()V
7: astore_1
8: aload_0
9: getfield      #514                // Field playerList:Lnet/minecraft/server/dedicated/DedicatedPlayerList;
12: invokevirtual #3707               // Method net/minecraft/server/dedicated/DedicatedPlayerList.getWhiteList:()Lnet/minecraft/server/players/UserWhiteList;
15: invokevirtual #3710               // Method net/minecraft/server/players/UserWhiteList.getEntries:()Ljava/util/Collection;
18: invokeinterface #2743,  1         // InterfaceMethod java/util/Collection.iterator:()Ljava/util/Iterator;
23: astore_2
24: aload_2
25: invokeinterface #757,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
30: ifeq          64
33: aload_2
34: invokeinterface #761,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
39: checkcast     #3712               // class net/minecraft/server/players/UserWhiteListEntry
42: astore_3
43: aload_1
44: aload_0
45: aload_3
46: invokevirtual #3713               // Method net/minecraft/server/players/UserWhiteListEntry.getUser:()Ljava/lang/Object;
49: checkcast     #3516               // class com/mojang/authlib/GameProfile
52: invokevirtual #3549               // Method getOfflinePlayer:(Lcom/mojang/authlib/GameProfile;)Lorg/bukkit/OfflinePlayer;
55: invokeinterface #3472,  2         // InterfaceMethod java/util/Set.add:(Ljava/lang/Object;)Z
60: pop
61: goto          24
64: aload_1
65: areturn
```

## isTickingWorlds()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #510                // Field console:Lnet/minecraft/server/dedicated/DedicatedServer;
4: getfield      #1576               // Field net/minecraft/server/MinecraftServer.isIteratingOverLevels:Z
7: ireturn
```

## matchPlayer(Ljava/lang/String;)Ljava/util/List;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1293               // String partialName cannot be null
12: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: new           #765                // class java/util/ArrayList
18: dup
19: invokespecial #766                // Method java/util/ArrayList."<init>":()V
22: astore_2
23: aload_0
24: invokevirtual #1248               // Method getOnlinePlayers:()Ljava/util/List;
27: invokeinterface #776,  1          // InterfaceMethod java/util/List.iterator:()Ljava/util/Iterator;
32: astore_3
33: aload_3
34: invokeinterface #757,  1          // InterfaceMethod java/util/Iterator.hasNext:()Z
39: ifeq          122
42: aload_3
43: invokeinterface #761,  1          // InterfaceMethod java/util/Iterator.next:()Ljava/lang/Object;
48: checkcast     #1235               // class org/bukkit/entity/Player
51: astore        4
53: aload         4
55: invokeinterface #1249,  1         // InterfaceMethod org/bukkit/entity/Player.getName:()Ljava/lang/String;
60: astore        5
62: aload_1
63: aload         5
65: invokevirtual #1296               // Method java/lang/String.equalsIgnoreCase:(Ljava/lang/String;)Z
68: ifeq          89
71: aload_2
72: invokeinterface #1297,  1         // InterfaceMethod java/util/List.clear:()V
77: aload_2
78: aload         4
80: invokeinterface #1054,  2         // InterfaceMethod java/util/List.add:(Ljava/lang/Object;)Z
85: pop
86: goto          122
89: aload         5
91: getstatic     #1241               // Field java/util/Locale.ROOT:Ljava/util/Locale;
94: invokevirtual #1245               // Method java/lang/String.toLowerCase:(Ljava/util/Locale;)Ljava/lang/String;
97: aload_1
98: getstatic     #1241               // Field java/util/Locale.ROOT:Ljava/util/Locale;
101: invokevirtual #1245               // Method java/lang/String.toLowerCase:(Ljava/util/Locale;)Ljava/lang/String;
104: invokevirtual #1300               // Method java/lang/String.contains:(Ljava/lang/CharSequence;)Z
107: ifeq          119
110: aload_2
111: aload         4
113: invokeinterface #1054,  2         // InterfaceMethod java/util/List.add:(Ljava/lang/Object;)Z
118: pop
119: goto          33
122: aload_2
123: areturn
```

## motd(Lnet/kyori/adventure/text/Component;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedServer.motd(Lnet/kyori/adventure/text/Component;)V` — 없음

```
0: aload_0
1: getfield      #510                // Field console:Lnet/minecraft/server/dedicated/DedicatedServer;
4: aload_1
5: invokevirtual #3942               // Method net/minecraft/server/dedicated/DedicatedServer.motd:(Lnet/kyori/adventure/text/Component;)V
8: return
```

## recipeIterator()Ljava/util/Iterator;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: new           #3165               // class org/bukkit/craftbukkit/inventory/RecipeIterator
3: dup
4: invokespecial #3166               // Method org/bukkit/craftbukkit/inventory/RecipeIterator."<init>":()V
7: areturn
```

## reload()V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedServerSettings.<init>(Ljoptsimple/OptionSet;)V` — 클래스 없음
  - `net/minecraft/server/dedicated/DedicatedServerSettings.getProperties()Lnet/minecraft/server/dedicated/DedicatedServerProperties;` — 클래스 없음
  - `net/minecraft/server/dedicated/DedicatedServer.setPvpAllowed(Z)V` — 없음
  - `net/minecraft/server/dedicated/DedicatedServer.setFlightAllowed(Z)V` — 없음
  - `net/minecraft/server/dedicated/DedicatedServer.setMotd(Ljava/lang/String;)V` — 없음
  - `net/minecraft/server/dedicated/DedicatedPlayerList.getIpBans()Lnet/minecraft/server/players/IpBanList;` — 없음
  - `net/minecraft/server/players/IpBanList.load()V` — 클래스 없음
  - `net/minecraft/server/dedicated/DedicatedPlayerList.getBans()Lnet/minecraft/server/players/UserBanList;` — 없음
  - `net/minecraft/server/players/UserBanList.load()V` — 클래스 없음
  - `net/minecraft/server/dedicated/DedicatedServer.getAllLevels()Ljava/lang/Iterable;` — 없음
  - `net/minecraft/world/level/storage/PrimaryLevelData.getDifficulty()Lnet/minecraft/world/Difficulty;` — 구현
  - `net/minecraft/server/level/ServerLevel.setSpawnSettings(ZZ)V` — 없음
  - `net/minecraft/server/dedicated/DedicatedServer.isDebugging()Z` — 없음

```
0: getstatic     #1715               // Field io/papermc/paper/plugin/lifecycle/event/LifecycleEventRunner.INSTANCE:Lio/papermc/paper/plugin/lifecycle/event/LifecycleEventRunner;
3: invokevirtual #1718               // Method io/papermc/paper/plugin/lifecycle/event/LifecycleEventRunner.blocksPluginReloading:()Z
6: ifeq          20
9: new           #1720               // class java/lang/IllegalStateException
12: dup
13: ldc_w         #1722               // String A lifecycle event handler has been registered which makes reloading plugins not possible
16: invokespecial #1724               // Method java/lang/IllegalStateException."<init>":(Ljava/lang/String;)V
19: athrow
20: iconst_0
21: putstatic     #1729               // Field org/spigotmc/WatchdogThread.hasStarted:Z
24: aload_0
25: dup
26: getfield      #1731               // Field reloadCount:I
29: iconst_1
30: iadd
31: putfield      #1731               // Field reloadCount:I
34: aload_0
35: aload_0
36: invokevirtual #645                // Method getConfigFile:()Ljava/io/File;
39: invokestatic  #651                // Method org/bukkit/configuration/file/YamlConfiguration.loadConfiguration:(Ljava/io/File;)Lorg/bukkit/configuration/file/YamlConfiguration;
42: putfield      #653                // Field configuration:Lorg/bukkit/configuration/file/YamlConfiguration;
45: aload_0
46: aload_0
47: invokevirtual #723                // Method getCommandsConfigFile:()Ljava/io/File;
50: invokestatic  #651                // Method org/bukkit/configuration/file/YamlConfiguration.loadConfiguration:(Ljava/io/File;)Lorg/bukkit/configuration/file/YamlConfiguration;
53: putfield      #731                // Field commandsConfiguration:Lorg/bukkit/configuration/file/YamlConfiguration;
56: aload_0
57: getfield      #510                // Field console:Lnet/minecraft/server/dedicated/DedicatedServer;
60: new           #1733               // class net/minecraft/server/dedicated/DedicatedServerSettings
63: dup
64: aload_0
65: getfield      #510                // Field console:Lnet/minecraft/server/dedicated/DedicatedServer;
68: getfield      #939                // Field net/minecraft/server/MinecraftServer.options:Ljoptsimple/OptionSet;
71: invokespecial #1736               // Method net/minecraft/server/dedicated/DedicatedServerSettings."<init>":(Ljoptsimple/OptionSet;)V
74: putfield      #1740               // Field net/minecraft/server/dedicated/DedicatedServer.settings:Lnet/minecraft/server/dedicated/DedicatedServerSettings;
77: aload_0
78: getfield      #510                // Field console:Lnet/minecraft/server/dedicated/DedicatedServer;
81: getfield      #1740               // Field net/minecraft/server/dedicated/DedicatedServer.settings:Lnet/minecraft/server/dedicated/DedicatedServerSettings;
84: invokevirtual #1741               // Method net/minecraft/server/dedicated/DedicatedServerSettings.getProperties:()Lnet/minecraft/server/dedicated/DedicatedServerProperties;
87: astore_1
88: aload_0
89: getfield      #510                // Field console:Lnet/minecraft/server/dedicated/DedicatedServer;
92: aload_1
93: getfield      #1744               // Field net/minecraft/server/dedicated/DedicatedServerProperties.pvp:Z
96: invokevirtual #1747               // Method net/minecraft/server/dedicated/DedicatedServer.setPvpAllowed:(Z)V
99: aload_0
100: getfield      #510                // Field console:Lnet/minecraft/server/dedicated/DedicatedServer;
103: aload_1
104: getfield      #1750               // Field net/minecraft/server/dedicated/DedicatedServerProperties.allowFlight:Z
107: invokevirtual #1753               // Method net/minecraft/server/dedicated/DedicatedServer.setFlightAllowed:(Z)V
110: aload_0
111: getfield      #510                // Field console:Lnet/minecraft/server/dedicated/DedicatedServer;
114: aload_1
115: getfield      #1756               // Field net/minecraft/server/dedicated/DedicatedServerProperties.motd:Ljava/lang/String;
118: invokevirtual #1759               // Method net/minecraft/server/dedicated/DedicatedServer.setMotd:(Ljava/lang/String;)V
121: aload_0
122: invokevirtual #811                // Method overrideSpawnLimits:()V
125: aload_0
126: aload_0
127: getfield      #653                // Field configuration:Lorg/bukkit/configuration/file/YamlConfiguration;
130: ldc_w         #822                // String settings.deprecated-verbose
133: invokevirtual #823                // Method org/bukkit/configuration/file/YamlConfiguration.getString:(Ljava/lang/String;)Ljava/lang/String;
136: invokestatic  #827                // Method org/bukkit/Warning$WarningState.value:(Ljava/lang/String;)Lorg/bukkit/Warning$WarningState;
139: putfield      #474                // Field warningState:Lorg/bukkit/Warning$WarningState;
142: getstatic     #833                // Field net/minecraft/server/level/TicketType.PLUGIN:Lnet/minecraft/server/level/TicketType;
145: bipush        20
147: aload_0
148: getfield      #653                // Field configuration:Lorg/bukkit/configuration/file/YamlConfiguration;
151: ldc_w         #835                // String chunk-gc.period-in-ticks
154: invokevirtual #817                // Method org/bukkit/configuration/file/YamlConfiguration.getInt:(Ljava/lang/String;)I
157: invokestatic  #841                // Method java/lang/Math.min:(II)I
160: i2l
161: putfield      #845                // Field net/minecraft/server/level/TicketType.timeout:J
164: aload_0
165: aload_0
166: getfield      #653                // Field configuration:Lorg/bukkit/configuration/file/YamlConfiguration;
169: ldc_w         #847                // String settings.minimum-api
172: invokevirtual #823                // Method org/bukkit/configuration/file/YamlConfiguration.getString:(Ljava/lang/String;)Ljava/lang/String;
175: invokestatic  #853                // Method org/bukkit/craftbukkit/util/ApiVersion.getOrCreateVersion:(Ljava/lang/String;)Lorg/bukkit/craftbukkit/util/ApiVersion;
178: putfield      #855                // Field minimumAPI:Lorg/bukkit/craftbukkit/util/ApiVersion;
... (생략)
```

## reloadCommandAliases()Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #4861               // Method getCommandAliases:()Ljava/util/Map;
4: invokeinterface #4864,  1         // InterfaceMethod java/util/Map.keySet:()Ljava/util/Set;
9: invokeinterface #4865,  1         // InterfaceMethod java/util/Set.stream:()Ljava/util/stream/Stream;
14: invokedynamic #4871,  0           // InvokeDynamic #60:apply:()Ljava/util/function/Function;
19: invokeinterface #3598,  2         // InterfaceMethod java/util/stream/Stream.map:(Ljava/util/function/Function;)Ljava/util/stream/Stream;
24: invokestatic  #3604               // Method java/util/stream/Collectors.toSet:()Ljava/util/stream/Collector;
27: invokeinterface #3608,  2         // InterfaceMethod java/util/stream/Stream.collect:(Ljava/util/stream/Collector;)Ljava/lang/Object;
32: checkcast     #748                // class java/util/Set
35: astore_1
36: aload_0
37: invokevirtual #4002               // Method getCommandMap:()Lorg/bukkit/command/SimpleCommandMap;
40: invokevirtual #4874               // Method org/bukkit/command/SimpleCommandMap.getKnownCommands:()Ljava/util/Map;
43: invokeinterface #4864,  1         // InterfaceMethod java/util/Map.keySet:()Ljava/util/Set;
48: aload_1
49: dup
50: invokestatic  #877                // Method java/util/Objects.requireNonNull:(Ljava/lang/Object;)Ljava/lang/Object;
53: pop
54: invokedynamic #892,  0            // InvokeDynamic #1:test:(Ljava/util/Set;)Ljava/util/function/Predicate;
59: invokeinterface #4878,  2         // InterfaceMethod java/util/Set.removeIf:(Ljava/util/function/Predicate;)Z
64: pop
65: aload_0
66: invokevirtual #723                // Method getCommandsConfigFile:()Ljava/io/File;
69: astore_2
70: aload_0
71: getfield      #731                // Field commandsConfiguration:Lorg/bukkit/configuration/file/YamlConfiguration;
74: aload_2
75: invokevirtual #4880               // Method org/bukkit/configuration/file/YamlConfiguration.load:(Ljava/io/File;)V
78: goto          106
81: astore_3
82: iconst_0
83: ireturn
84: astore_3
85: invokestatic  #4825               // Method org/bukkit/Bukkit.getLogger:()Ljava/util/logging/Logger;
88: getstatic     #988                // Field java/util/logging/Level.SEVERE:Ljava/util/logging/Level;
91: aload_2
92: invokestatic  #991                // Method java/lang/String.valueOf:(Ljava/lang/Object;)Ljava/lang/String;
95: invokedynamic #4883,  0           // InvokeDynamic #61:makeConcatWithConstants:(Ljava/lang/String;)Ljava/lang/String;
100: aload_3
101: invokevirtual #998                // Method java/util/logging/Logger.log:(Ljava/util/logging/Level;Ljava/lang/String;Ljava/lang/Throwable;)V
104: iconst_0
105: ireturn
106: aload_0
107: getfield      #604                // Field commandMap:Lorg/bukkit/craftbukkit/command/CraftCommandMap;
110: invokevirtual #1124               // Method org/bukkit/craftbukkit/command/CraftCommandMap.registerServerAliases:()V
113: iconst_1
114: ireturn
```

## reloadData()V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/commands/ReloadCommand.reload(Lnet/minecraft/server/MinecraftServer;)V` — 클래스 없음

```
0: aload_0
1: getfield      #510                // Field console:Lnet/minecraft/server/dedicated/DedicatedServer;
4: invokestatic  #2015               // Method net/minecraft/server/commands/ReloadCommand.reload:(Lnet/minecraft/server/MinecraftServer;)V
7: return
```

## reloadWhitelist()V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedPlayerList.reloadWhiteList()V` — 없음

```
0: aload_0
1: getfield      #514                // Field playerList:Lnet/minecraft/server/dedicated/DedicatedPlayerList;
4: invokevirtual #3730               // Method net/minecraft/server/dedicated/DedicatedPlayerList.reloadWhiteList:()V
7: return
```

## removeBossBar(Lorg/bukkit/NamespacedKey;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedServer.getCustomBossEvents()Lnet/minecraft/server/bossevents/CustomBossEvents;` — 없음
  - `net/minecraft/server/bossevents/CustomBossEvents.get(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/server/bossevents/CustomBossEvent;` — 클래스 없음
  - `net/minecraft/server/bossevents/CustomBossEvents.remove(Lnet/minecraft/server/bossevents/CustomBossEvent;)V` — 클래스 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #4254               // String key
12: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: invokevirtual #565                // Method getServer:()Lnet/minecraft/server/dedicated/DedicatedServer;
19: invokevirtual #4193               // Method net/minecraft/server/dedicated/DedicatedServer.getCustomBossEvents:()Lnet/minecraft/server/bossevents/CustomBossEvents;
22: astore_2
23: aload_2
24: aload_1
25: invokestatic  #2932               // Method org/bukkit/craftbukkit/util/CraftNamespacedKey.toMinecraft:(Lorg/bukkit/NamespacedKey;)Lnet/minecraft/resources/ResourceLocation;
28: invokevirtual #4257               // Method net/minecraft/server/bossevents/CustomBossEvents.get:(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/server/bossevents/CustomBossEvent;
31: astore_3
32: aload_3
33: ifnull        43
36: aload_2
37: aload_3
38: invokevirtual #4265               // Method net/minecraft/server/bossevents/CustomBossEvents.remove:(Lnet/minecraft/server/bossevents/CustomBossEvent;)V
41: iconst_1
42: ireturn
43: iconst_0
44: ireturn
```

## removeRecipe(Lorg/bukkit/NamespacedKey;)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: iconst_0
3: invokevirtual #3175               // Method removeRecipe:(Lorg/bukkit/NamespacedKey;Z)Z
6: ireturn
```

## removeRecipe(Lorg/bukkit/NamespacedKey;Z)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedServer.getRecipeManager()Lnet/minecraft/world/item/crafting/RecipeManager;` — 없음
  - `net/minecraft/world/item/crafting/RecipeManager.removeRecipe(Lnet/minecraft/resources/ResourceLocation;)Z` — 클래스 없음
  - `net/minecraft/server/dedicated/DedicatedPlayerList.reloadRecipeData()V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #3177               // String recipeKey == null
12: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_1
16: invokestatic  #2932               // Method org/bukkit/craftbukkit/util/CraftNamespacedKey.toMinecraft:(Lorg/bukkit/NamespacedKey;)Lnet/minecraft/resources/ResourceLocation;
19: astore_3
20: aload_0
21: invokevirtual #565                // Method getServer:()Lnet/minecraft/server/dedicated/DedicatedServer;
24: invokevirtual #2926               // Method net/minecraft/server/dedicated/DedicatedServer.getRecipeManager:()Lnet/minecraft/world/item/crafting/RecipeManager;
27: aload_3
28: invokevirtual #3180               // Method net/minecraft/world/item/crafting/RecipeManager.removeRecipe:(Lnet/minecraft/resources/ResourceLocation;)Z
31: istore        4
33: iload         4
35: ifeq          49
38: iload_2
39: ifeq          49
42: aload_0
43: getfield      #514                // Field playerList:Lnet/minecraft/server/dedicated/DedicatedPlayerList;
46: invokevirtual #2023               // Method net/minecraft/server/dedicated/DedicatedPlayerList.reloadRecipeData:()V
49: iload         4
51: ireturn
```

## resetRecipes()V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #1871               // Method reloadData:()V
4: return
```

## savePlayers()V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedPlayerList.saveAll()V` — 없음

```
0: aload_0
1: invokevirtual #2798               // Method checkSaveState:()V
4: aload_0
5: getfield      #514                // Field playerList:Lnet/minecraft/server/dedicated/DedicatedPlayerList;
8: invokevirtual #2801               // Method net/minecraft/server/dedicated/DedicatedPlayerList.saveAll:()V
11: return
```

## setMaxPlayers(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: iload_1
1: iflt          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1312               // String maxPlayers must be >= 0
12: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: getfield      #514                // Field playerList:Lnet/minecraft/server/dedicated/DedicatedPlayerList;
19: iload_1
20: putfield      #1315               // Field net/minecraft/server/players/PlayerList.maxPlayers:I
23: return
```

## setMotd(Ljava/lang/String;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedServer.setMotd(Ljava/lang/String;)V` — 없음

```
0: aload_0
1: getfield      #510                // Field console:Lnet/minecraft/server/dedicated/DedicatedServer;
4: aload_1
5: invokevirtual #1759               // Method net/minecraft/server/dedicated/DedicatedServer.setMotd:(Ljava/lang/String;)V
8: return
```

## setWhitelistEnforced(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedServer.setEnforceWhitelist(Z)V` — 없음

```
0: aload_0
1: getfield      #510                // Field console:Lnet/minecraft/server/dedicated/DedicatedServer;
4: iload_1
5: invokevirtual #3699               // Method net/minecraft/server/dedicated/DedicatedServer.setEnforceWhitelist:(Z)V
8: return
```

## shouldSendChatPreviews()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: iconst_0
1: ireturn
```

## shutdownMessage()Lnet/kyori/adventure/text/Component;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #3208               // Method getShutdownMessage:()Ljava/lang/String;
4: astore_1
5: aload_1
6: ifnull        21
9: invokestatic  #3214               // InterfaceMethod net/kyori/adventure/text/serializer/legacy/LegacyComponentSerializer.legacySection:()Lnet/kyori/adventure/text/serializer/legacy/LegacyComponentSerializer;
12: aload_1
13: invokeinterface #3218,  2         // InterfaceMethod net/kyori/adventure/text/serializer/legacy/LegacyComponentSerializer.deserialize:(Ljava/lang/String;)Lnet/kyori/adventure/text/TextComponent;
18: goto          22
21: aconst_null
22: areturn
```

## suggestPlayerNamesWhenNullTabCompletions()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: invokestatic  #1076               // Method io/papermc/paper/configuration/GlobalConfiguration.get:()Lio/papermc/paper/configuration/GlobalConfiguration;
3: getfield      #4888               // Field io/papermc/paper/configuration/GlobalConfiguration.commands:Lio/papermc/paper/configuration/GlobalConfiguration$Commands;
6: getfield      #4890               // Field io/papermc/paper/configuration/GlobalConfiguration$Commands.suggestPlayerNamesWhenNullTabCompletions:Z
9: ireturn
```

## unbanIP(Ljava/lang/String;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        15
4: aload_1
5: invokevirtual #3540               // Method java/lang/String.isBlank:()Z
8: ifne          15
11: iconst_1
12: goto          16
15: iconst_0
16: ldc_w         #3611               // String Address cannot be null or blank.
19: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
22: aload_0
23: getstatic     #3615               // Field org/bukkit/BanList$Type.IP:Lorg/bukkit/BanList$Type;
26: invokevirtual #3619               // Method getBanList:(Lorg/bukkit/BanList$Type;)Lorg/bukkit/BanList;
29: aload_1
30: invokeinterface #3628,  2         // InterfaceMethod org/bukkit/BanList.pardon:(Ljava/lang/String;)V
35: return
```

## unbanIP(Ljava/net/InetAddress;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #3631               // String Address cannot be null.
12: invokestatic  #1230               // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: getstatic     #3615               // Field org/bukkit/BanList$Type.IP:Lorg/bukkit/BanList$Type;
19: invokevirtual #3619               // Method getBanList:(Lorg/bukkit/BanList$Type;)Lorg/bukkit/BanList;
22: checkcast     #3633               // class org/bukkit/craftbukkit/ban/CraftIpBanList
25: aload_1
26: invokevirtual #3641               // Method org/bukkit/craftbukkit/ban/CraftIpBanList.pardon:(Ljava/net/InetAddress;)V
29: return
```

## unloadWorld(Ljava/lang/String;Z)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_0
2: aload_1
3: invokevirtual #2162               // Method getWorld:(Ljava/lang/String;)Lorg/bukkit/World;
6: iload_2
7: invokevirtual #2701               // Method unloadWorld:(Lorg/bukkit/World;Z)Z
10: ireturn
```

## unloadWorld(Lorg/bukkit/World;Z)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/level/ServerLevel.dimension()Lnet/minecraft/resources/ResourceKey;` — 구현
  - `net/minecraft/server/dedicated/DedicatedServer.getLevel(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/server/level/ServerLevel;` — 없음
  - `net/minecraft/server/level/ServerLevel.players()Ljava/util/List;` — 구현
  - `net/minecraft/server/level/ServerLevel.getWorld()Lorg/bukkit/craftbukkit/CraftWorld;` — 없음
  - `net/minecraft/server/level/ServerLevel.save(Lnet/minecraft/util/ProgressListener;ZZ)V` — 던짐
  - `net/minecraft/server/level/ServerLevel.getChunkSource()Lnet/minecraft/server/level/ServerChunkCache;` — 구현
  - `net/minecraft/server/level/ServerChunkCache.close(Z)V` — 구현
  - `net/minecraft/world/level/storage/LevelStorageSource$LevelStorageAccess.close()V` — 구현
  - `net/minecraft/server/dedicated/DedicatedServer.removeLevel(Lnet/minecraft/server/level/ServerLevel;)V` — 없음

```
0: aload_1
1: ifnonnull     6
4: iconst_0
5: ireturn
6: aload_1
7: checkcast     #302                // class org/bukkit/craftbukkit/CraftWorld
10: invokevirtual #306                // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
13: astore_3
14: aload_0
15: getfield      #510                // Field console:Lnet/minecraft/server/dedicated/DedicatedServer;
18: aload_3
19: invokevirtual #2705               // Method net/minecraft/server/level/ServerLevel.dimension:()Lnet/minecraft/resources/ResourceKey;
22: invokevirtual #2709               // Method net/minecraft/server/dedicated/DedicatedServer.getLevel:(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/server/level/ServerLevel;
25: ifnonnull     30
28: iconst_0
29: ireturn
30: aload_3
31: invokevirtual #2705               // Method net/minecraft/server/level/ServerLevel.dimension:()Lnet/minecraft/resources/ResourceKey;
34: getstatic     #2710               // Field net/minecraft/world/level/Level.OVERWORLD:Lnet/minecraft/resources/ResourceKey;
37: if_acmpne     42
40: iconst_0
41: ireturn
42: aload_3
43: invokevirtual #2712               // Method net/minecraft/server/level/ServerLevel.players:()Ljava/util/List;
46: invokeinterface #1889,  1         // InterfaceMethod java/util/List.size:()I
51: ifle          56
54: iconst_0
55: ireturn
56: new           #2714               // class org/bukkit/event/world/WorldUnloadEvent
59: dup
60: aload_3
61: invokevirtual #2648               // Method net/minecraft/server/level/ServerLevel.getWorld:()Lorg/bukkit/craftbukkit/CraftWorld;
64: invokespecial #2715               // Method org/bukkit/event/world/WorldUnloadEvent."<init>":(Lorg/bukkit/World;)V
67: astore        4
69: aload_0
70: getfield      #611                // Field pluginManager:Lorg/bukkit/plugin/SimplePluginManager;
73: aload         4
75: invokevirtual #1690               // Method org/bukkit/plugin/SimplePluginManager.callEvent:(Lorg/bukkit/event/Event;)V
78: aload         4
80: invokevirtual #2718               // Method org/bukkit/event/world/WorldUnloadEvent.isCancelled:()Z
83: ifeq          88
86: iconst_0
87: ireturn
88: iload_2
89: ifeq          99
92: aload_3
93: aconst_null
94: iconst_1
95: iconst_0
96: invokevirtual #2721               // Method net/minecraft/server/level/ServerLevel.save:(Lnet/minecraft/util/ProgressListener;ZZ)V
99: aload_3
100: invokevirtual #2627               // Method net/minecraft/server/level/ServerLevel.getChunkSource:()Lnet/minecraft/server/level/ServerChunkCache;
103: iload_2
104: invokevirtual #2723               // Method net/minecraft/server/level/ServerChunkCache.close:(Z)V
107: aload_3
108: getfield      #2726               // Field net/minecraft/server/level/ServerLevel.convertable:Lnet/minecraft/world/level/storage/LevelStorageSource$LevelStorageAccess;
111: invokevirtual #2727               // Method net/minecraft/world/level/storage/LevelStorageSource$LevelStorageAccess.close:()V
114: goto          132
117: astore        5
119: aload_0
120: invokevirtual #635                // Method getLogger:()Ljava/util/logging/Logger;
123: getstatic     #988                // Field java/util/logging/Level.SEVERE:Ljava/util/logging/Level;
126: aconst_null
127: aload         5
129: invokevirtual #998                // Method java/util/logging/Logger.log:(Ljava/util/logging/Level;Ljava/lang/String;Ljava/lang/Throwable;)V
132: aload_0
133: getfield      #421                // Field worlds:Ljava/util/Map;
136: aload_1
137: invokeinterface #2728,  1         // InterfaceMethod org/bukkit/World.getName:()Ljava/lang/String;
142: getstatic     #1241               // Field java/util/Locale.ROOT:Ljava/util/Locale;
145: invokevirtual #1245               // Method java/lang/String.toLowerCase:(Ljava/util/Locale;)Ljava/lang/String;
148: invokeinterface #2731,  2         // InterfaceMethod java/util/Map.remove:(Ljava/lang/Object;)Ljava/lang/Object;
153: pop
154: aload_0
155: getfield      #510                // Field console:Lnet/minecraft/server/dedicated/DedicatedServer;
158: aload_3
159: invokevirtual #2734               // Method net/minecraft/server/dedicated/DedicatedServer.removeLevel:(Lnet/minecraft/server/level/ServerLevel;)V
162: iconst_1
163: ireturn
```

## updateRecipes()V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedPlayerList.reloadRecipeData()V` — 없음

```
0: aload_0
1: getfield      #514                // Field playerList:Lnet/minecraft/server/dedicated/DedicatedPlayerList;
4: invokevirtual #2023               // Method net/minecraft/server/dedicated/DedicatedPlayerList.reloadRecipeData:()V
7: return
```

## updateResources()V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.CraftServer`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/CraftServer.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/server/dedicated/DedicatedPlayerList.reloadResources()V` — 없음

```
0: aload_0
1: getfield      #514                // Field playerList:Lnet/minecraft/server/dedicated/DedicatedPlayerList;
4: invokevirtual #2019               // Method net/minecraft/server/dedicated/DedicatedPlayerList.reloadResources:()V
7: return
```

