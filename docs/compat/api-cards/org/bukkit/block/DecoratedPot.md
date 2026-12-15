# org.bukkit.block.DecoratedPot

빠진 추상 멤버 6개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getInventory()Lorg/bukkit/inventory/DecoratedPotInventory;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftDecoratedPot`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftDecoratedPot.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #54                 // Method isPlaced:()Z
4: ifne          12
7: aload_0
8: invokevirtual #56                 // Method getSnapshotInventory:()Lorg/bukkit/inventory/DecoratedPotInventory;
11: areturn
12: new           #40                 // class org/bukkit/craftbukkit/inventory/CraftInventoryDecoratedPot
15: dup
16: aload_0
17: invokevirtual #59                 // Method getTileEntity:()Lnet/minecraft/world/level/block/entity/BlockEntity;
20: checkcast     #46                 // class net/minecraft/world/Container
23: invokespecial #49                 // Method org/bukkit/craftbukkit/inventory/CraftInventoryDecoratedPot."<init>":(Lnet/minecraft/world/Container;)V
26: areturn
```

## getShards()Ljava/util/List;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftDecoratedPot`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftDecoratedPot.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/DecoratedPotBlockEntity.getDecorations()Lnet/minecraft/world/level/block/entity/PotDecorations;` — 없음
  - `net/minecraft/world/level/block/entity/PotDecorations.ordered()Ljava/util/List;` — 클래스 없음

```
0: aload_0
1: invokevirtual #44                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #72                 // class net/minecraft/world/level/block/entity/DecoratedPotBlockEntity
7: invokevirtual #151                // Method net/minecraft/world/level/block/entity/DecoratedPotBlockEntity.getDecorations:()Lnet/minecraft/world/level/block/entity/PotDecorations;
10: invokevirtual #256                // Method net/minecraft/world/level/block/entity/PotDecorations.ordered:()Ljava/util/List;
13: invokeinterface #262,  1          // InterfaceMethod java/util/List.stream:()Ljava/util/stream/Stream;
18: invokedynamic #276,  0            // InvokeDynamic #1:apply:()Ljava/util/function/Function;
23: invokeinterface #282,  2          // InterfaceMethod java/util/stream/Stream.map:(Ljava/util/function/Function;)Ljava/util/stream/Stream;
28: invokestatic  #288                // Method java/util/stream/Collectors.toUnmodifiableList:()Ljava/util/stream/Collector;
31: invokeinterface #292,  2          // InterfaceMethod java/util/stream/Stream.collect:(Ljava/util/stream/Collector;)Ljava/lang/Object;
36: checkcast     #258                // class java/util/List
39: areturn
```

## getSherd(Lorg/bukkit/block/DecoratedPot$Side;)Lorg/bukkit/Material;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftDecoratedPot`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftDecoratedPot.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/DecoratedPotBlockEntity.getDecorations()Lnet/minecraft/world/level/block/entity/PotDecorations;` — 없음
  - `net/minecraft/world/level/block/entity/PotDecorations.back()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/level/block/entity/PotDecorations.left()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/level/block/entity/PotDecorations.right()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/level/block/entity/PotDecorations.front()Ljava/util/Optional;` — 클래스 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #104                // String face must not be null
11: invokestatic  #110                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #44                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
18: checkcast     #72                 // class net/minecraft/world/level/block/entity/DecoratedPotBlockEntity
21: invokevirtual #151                // Method net/minecraft/world/level/block/entity/DecoratedPotBlockEntity.getDecorations:()Lnet/minecraft/world/level/block/entity/PotDecorations;
24: astore_2
25: getstatic     #155                // Field org/bukkit/craftbukkit/block/CraftDecoratedPot$1.$SwitchMap$org$bukkit$block$DecoratedPot$Side:[I
28: aload_1
29: invokevirtual #159                // Method org/bukkit/block/DecoratedPot$Side.ordinal:()I
32: iaload
33: tableswitch   { // 1 to 4
1: 64
2: 71
3: 78
4: 85
64: aload_2
65: invokevirtual #181                // Method net/minecraft/world/level/block/entity/PotDecorations.back:()Ljava/util/Optional;
68: goto          109
71: aload_2
72: invokevirtual #165                // Method net/minecraft/world/level/block/entity/PotDecorations.left:()Ljava/util/Optional;
75: goto          109
78: aload_2
79: invokevirtual #168                // Method net/minecraft/world/level/block/entity/PotDecorations.right:()Ljava/util/Optional;
82: goto          109
85: aload_2
86: invokevirtual #171                // Method net/minecraft/world/level/block/entity/PotDecorations.front:()Ljava/util/Optional;
89: goto          109
92: new           #183                // class java/lang/IllegalArgumentException
95: dup
96: aload_1
97: invokestatic  #189                // Method java/lang/String.valueOf:(Ljava/lang/Object;)Ljava/lang/String;
100: invokedynamic #201,  0            // InvokeDynamic #0:makeConcatWithConstants:(Ljava/lang/String;)Ljava/lang/String;
105: invokespecial #204                // Method java/lang/IllegalArgumentException."<init>":(Ljava/lang/String;)V
108: athrow
109: astore_3
110: aload_3
111: getstatic     #147                // Field net/minecraft/world/item/Items.BRICK:Lnet/minecraft/world/item/Item;
114: invokevirtual #216                // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
117: checkcast     #218                // class net/minecraft/world/item/Item
120: invokestatic  #221                // Method org/bukkit/craftbukkit/inventory/CraftItemType.minecraftToBukkit:(Lnet/minecraft/world/item/Item;)Lorg/bukkit/Material;
123: areturn
```

## getSherds()Ljava/util/Map;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftDecoratedPot`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftDecoratedPot.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/DecoratedPotBlockEntity.getDecorations()Lnet/minecraft/world/level/block/entity/PotDecorations;` — 없음
  - `net/minecraft/world/level/block/entity/PotDecorations.back()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/level/block/entity/PotDecorations.left()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/level/block/entity/PotDecorations.right()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/level/block/entity/PotDecorations.front()Ljava/util/Optional;` — 클래스 없음

```
0: aload_0
1: invokevirtual #44                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #72                 // class net/minecraft/world/level/block/entity/DecoratedPotBlockEntity
7: invokevirtual #151                // Method net/minecraft/world/level/block/entity/DecoratedPotBlockEntity.getDecorations:()Lnet/minecraft/world/level/block/entity/PotDecorations;
10: astore_1
11: new           #226                // class java/util/EnumMap
14: dup
15: ldc           #12                 // class org/bukkit/block/DecoratedPot$Side
17: invokespecial #229                // Method java/util/EnumMap."<init>":(Ljava/lang/Class;)V
20: astore_2
21: aload_2
22: getstatic     #232                // Field org/bukkit/block/DecoratedPot$Side.BACK:Lorg/bukkit/block/DecoratedPot$Side;
25: aload_1
26: invokevirtual #181                // Method net/minecraft/world/level/block/entity/PotDecorations.back:()Ljava/util/Optional;
29: getstatic     #147                // Field net/minecraft/world/item/Items.BRICK:Lnet/minecraft/world/item/Item;
32: invokevirtual #216                // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
35: checkcast     #218                // class net/minecraft/world/item/Item
38: invokestatic  #221                // Method org/bukkit/craftbukkit/inventory/CraftItemType.minecraftToBukkit:(Lnet/minecraft/world/item/Item;)Lorg/bukkit/Material;
41: invokeinterface #238,  3          // InterfaceMethod java/util/Map.put:(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
46: pop
47: aload_2
48: getstatic     #241                // Field org/bukkit/block/DecoratedPot$Side.LEFT:Lorg/bukkit/block/DecoratedPot$Side;
51: aload_1
52: invokevirtual #165                // Method net/minecraft/world/level/block/entity/PotDecorations.left:()Ljava/util/Optional;
55: getstatic     #147                // Field net/minecraft/world/item/Items.BRICK:Lnet/minecraft/world/item/Item;
58: invokevirtual #216                // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
61: checkcast     #218                // class net/minecraft/world/item/Item
64: invokestatic  #221                // Method org/bukkit/craftbukkit/inventory/CraftItemType.minecraftToBukkit:(Lnet/minecraft/world/item/Item;)Lorg/bukkit/Material;
67: invokeinterface #238,  3          // InterfaceMethod java/util/Map.put:(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
72: pop
73: aload_2
74: getstatic     #244                // Field org/bukkit/block/DecoratedPot$Side.RIGHT:Lorg/bukkit/block/DecoratedPot$Side;
77: aload_1
78: invokevirtual #168                // Method net/minecraft/world/level/block/entity/PotDecorations.right:()Ljava/util/Optional;
81: getstatic     #147                // Field net/minecraft/world/item/Items.BRICK:Lnet/minecraft/world/item/Item;
84: invokevirtual #216                // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
87: checkcast     #218                // class net/minecraft/world/item/Item
90: invokestatic  #221                // Method org/bukkit/craftbukkit/inventory/CraftItemType.minecraftToBukkit:(Lnet/minecraft/world/item/Item;)Lorg/bukkit/Material;
93: invokeinterface #238,  3          // InterfaceMethod java/util/Map.put:(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
98: pop
99: aload_2
100: getstatic     #247                // Field org/bukkit/block/DecoratedPot$Side.FRONT:Lorg/bukkit/block/DecoratedPot$Side;
103: aload_1
104: invokevirtual #171                // Method net/minecraft/world/level/block/entity/PotDecorations.front:()Ljava/util/Optional;
107: getstatic     #147                // Field net/minecraft/world/item/Items.BRICK:Lnet/minecraft/world/item/Item;
110: invokevirtual #216                // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
113: checkcast     #218                // class net/minecraft/world/item/Item
116: invokestatic  #221                // Method org/bukkit/craftbukkit/inventory/CraftItemType.minecraftToBukkit:(Lnet/minecraft/world/item/Item;)Lorg/bukkit/Material;
119: invokeinterface #238,  3          // InterfaceMethod java/util/Map.put:(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
124: pop
125: aload_2
126: areturn
```

## getSnapshotInventory()Lorg/bukkit/inventory/DecoratedPotInventory;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftDecoratedPot`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftDecoratedPot.java`
- 부르는 NMS 메서드: 없음

```
0: new           #40                 // class org/bukkit/craftbukkit/inventory/CraftInventoryDecoratedPot
3: dup
4: aload_0
5: invokevirtual #44                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
8: checkcast     #46                 // class net/minecraft/world/Container
11: invokespecial #49                 // Method org/bukkit/craftbukkit/inventory/CraftInventoryDecoratedPot."<init>":(Lnet/minecraft/world/Container;)V
14: areturn
```

## setSherd(Lorg/bukkit/block/DecoratedPot$Side;Lorg/bukkit/Material;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftDecoratedPot`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftDecoratedPot.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/DecoratedPotBlockEntity.getDecorations()Lnet/minecraft/world/level/block/entity/PotDecorations;` — 없음
  - `net/minecraft/world/level/block/entity/PotDecorations.left()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/level/block/entity/PotDecorations.right()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/level/block/entity/PotDecorations.front()Ljava/util/Optional;` — 클래스 없음
  - `net/minecraft/world/level/block/entity/PotDecorations.<init>(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/Optional;Ljava/util/Optional;)V` — 클래스 없음
  - `net/minecraft/world/level/block/entity/PotDecorations.back()Ljava/util/Optional;` — 클래스 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #104                // String face must not be null
11: invokestatic  #110                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_2
15: ifnull        37
18: aload_2
19: getstatic     #116                // Field org/bukkit/Material.BRICK:Lorg/bukkit/Material;
22: if_acmpeq     37
25: getstatic     #122                // Field org/bukkit/Tag.ITEMS_DECORATED_POT_SHERDS:Lorg/bukkit/Tag;
28: aload_2
29: invokeinterface #126,  2          // InterfaceMethod org/bukkit/Tag.isTagged:(Lorg/bukkit/Keyed;)Z
34: ifeq          41
37: iconst_1
38: goto          42
41: iconst_0
42: ldc           #128                // String sherd is not a valid sherd material: %s
44: aload_2
45: invokestatic  #131                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;)V
48: aload_2
49: ifnull        62
52: aload_2
53: invokestatic  #136                // Method org/bukkit/craftbukkit/inventory/CraftItemType.bukkitToMinecraft:(Lorg/bukkit/Material;)Lnet/minecraft/world/item/Item;
56: invokestatic  #142                // Method java/util/Optional.of:(Ljava/lang/Object;)Ljava/util/Optional;
59: goto          68
62: getstatic     #147                // Field net/minecraft/world/item/Items.BRICK:Lnet/minecraft/world/item/Item;
65: invokestatic  #142                // Method java/util/Optional.of:(Ljava/lang/Object;)Ljava/util/Optional;
68: astore_3
69: aload_0
70: invokevirtual #44                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
73: checkcast     #72                 // class net/minecraft/world/level/block/entity/DecoratedPotBlockEntity
76: invokevirtual #151                // Method net/minecraft/world/level/block/entity/DecoratedPotBlockEntity.getDecorations:()Lnet/minecraft/world/level/block/entity/PotDecorations;
79: astore        4
81: getstatic     #155                // Field org/bukkit/craftbukkit/block/CraftDecoratedPot$1.$SwitchMap$org$bukkit$block$DecoratedPot$Side:[I
84: aload_1
85: invokevirtual #159                // Method org/bukkit/block/DecoratedPot$Side.ordinal:()I
88: iaload
89: tableswitch   { // 1 to 4
1: 120
2: 156
3: 192
4: 228
120: aload_0
121: invokevirtual #44                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
124: checkcast     #72                 // class net/minecraft/world/level/block/entity/DecoratedPotBlockEntity
127: new           #161                // class net/minecraft/world/level/block/entity/PotDecorations
130: dup
131: aload_3
132: aload         4
134: invokevirtual #165                // Method net/minecraft/world/level/block/entity/PotDecorations.left:()Ljava/util/Optional;
137: aload         4
139: invokevirtual #168                // Method net/minecraft/world/level/block/entity/PotDecorations.right:()Ljava/util/Optional;
142: aload         4
144: invokevirtual #171                // Method net/minecraft/world/level/block/entity/PotDecorations.front:()Ljava/util/Optional;
147: invokespecial #174                // Method net/minecraft/world/level/block/entity/PotDecorations."<init>":(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/Optional;Ljava/util/Optional;)V
150: putfield      #178                // Field net/minecraft/world/level/block/entity/DecoratedPotBlockEntity.decorations:Lnet/minecraft/world/level/block/entity/PotDecorations;
153: goto          281
156: aload_0
157: invokevirtual #44                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
160: checkcast     #72                 // class net/minecraft/world/level/block/entity/DecoratedPotBlockEntity
163: new           #161                // class net/minecraft/world/level/block/entity/PotDecorations
166: dup
167: aload         4
169: invokevirtual #181                // Method net/minecraft/world/level/block/entity/PotDecorations.back:()Ljava/util/Optional;
172: aload_3
173: aload         4
175: invokevirtual #168                // Method net/minecraft/world/level/block/entity/PotDecorations.right:()Ljava/util/Optional;
178: aload         4
180: invokevirtual #171                // Method net/minecraft/world/level/block/entity/PotDecorations.front:()Ljava/util/Optional;
183: invokespecial #174                // Method net/minecraft/world/level/block/entity/PotDecorations."<init>":(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/Optional;Ljava/util/Optional;)V
186: putfield      #178                // Field net/minecraft/world/level/block/entity/DecoratedPotBlockEntity.decorations:Lnet/minecraft/world/level/block/entity/PotDecorations;
189: goto          281
192: aload_0
193: invokevirtual #44                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
196: checkcast     #72                 // class net/minecraft/world/level/block/entity/DecoratedPotBlockEntity
199: new           #161                // class net/minecraft/world/level/block/entity/PotDecorations
202: dup
... (생략)
```

