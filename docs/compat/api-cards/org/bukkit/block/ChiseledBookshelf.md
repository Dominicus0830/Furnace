# org.bukkit.block.ChiseledBookshelf

빠진 추상 멤버 5개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getInventory()Lorg/bukkit/inventory/ChiseledBookshelfInventory;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftChiseledBookshelf`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftChiseledBookshelf.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #56                 // Method isPlaced:()Z
4: ifne          12
7: aload_0
8: invokevirtual #58                 // Method getSnapshotInventory:()Lorg/bukkit/inventory/ChiseledBookshelfInventory;
11: areturn
12: new           #48                 // class org/bukkit/craftbukkit/inventory/CraftInventoryChiseledBookshelf
15: dup
16: aload_0
17: invokevirtual #61                 // Method getTileEntity:()Lnet/minecraft/world/level/block/entity/BlockEntity;
20: checkcast     #36                 // class net/minecraft/world/level/block/entity/ChiseledBookShelfBlockEntity
23: invokespecial #51                 // Method org/bukkit/craftbukkit/inventory/CraftInventoryChiseledBookshelf."<init>":(Lnet/minecraft/world/level/block/entity/ChiseledBookShelfBlockEntity;)V
26: areturn
```

## getLastInteractedSlot()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftChiseledBookshelf`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftChiseledBookshelf.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/ChiseledBookShelfBlockEntity.getLastInteractedSlot()I` — 없음

```
0: aload_0
1: invokevirtual #34                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #36                 // class net/minecraft/world/level/block/entity/ChiseledBookShelfBlockEntity
7: invokevirtual #38                 // Method net/minecraft/world/level/block/entity/ChiseledBookShelfBlockEntity.getLastInteractedSlot:()I
10: ireturn
```

## getSlot(Lorg/bukkit/util/Vector;)I

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftChiseledBookshelf`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftChiseledBookshelf.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/phys/Vec2.<init>(FF)V` — 구현

```
0: aload_0
1: invokevirtual #67                 // Method getBlockData:()Lorg/bukkit/block/data/BlockData;
4: checkcast     #69                 // class org/bukkit/block/data/Directional
7: invokeinterface #73,  1           // InterfaceMethod org/bukkit/block/data/Directional.getFacing:()Lorg/bukkit/block/BlockFace;
12: astore_2
13: getstatic     #77                 // Field org/bukkit/craftbukkit/block/CraftChiseledBookshelf$1.$SwitchMap$org$bukkit$block$BlockFace:[I
16: aload_2
17: invokevirtual #82                 // Method org/bukkit/block/BlockFace.ordinal:()I
20: iaload
21: tableswitch   { // 1 to 6
1: 60
2: 83
3: 104
4: 125
5: 148
6: 148
60: new           #84                 // class net/minecraft/world/phys/Vec2
63: dup
64: dconst_1
65: aload_1
66: invokevirtual #90                 // Method org/bukkit/util/Vector.getX:()D
69: dsub
70: d2f
71: aload_1
72: invokevirtual #93                 // Method org/bukkit/util/Vector.getY:()D
75: d2f
76: invokespecial #96                 // Method net/minecraft/world/phys/Vec2."<init>":(FF)V
79: astore_3
80: goto          150
83: new           #84                 // class net/minecraft/world/phys/Vec2
86: dup
87: aload_1
88: invokevirtual #90                 // Method org/bukkit/util/Vector.getX:()D
91: d2f
92: aload_1
93: invokevirtual #93                 // Method org/bukkit/util/Vector.getY:()D
96: d2f
97: invokespecial #96                 // Method net/minecraft/world/phys/Vec2."<init>":(FF)V
100: astore_3
101: goto          150
104: new           #84                 // class net/minecraft/world/phys/Vec2
107: dup
108: aload_1
109: invokevirtual #99                 // Method org/bukkit/util/Vector.getZ:()D
112: d2f
113: aload_1
114: invokevirtual #93                 // Method org/bukkit/util/Vector.getY:()D
117: d2f
118: invokespecial #96                 // Method net/minecraft/world/phys/Vec2."<init>":(FF)V
121: astore_3
122: goto          150
125: new           #84                 // class net/minecraft/world/phys/Vec2
128: dup
129: dconst_1
130: aload_1
131: invokevirtual #99                 // Method org/bukkit/util/Vector.getZ:()D
134: dsub
135: d2f
136: aload_1
137: invokevirtual #93                 // Method org/bukkit/util/Vector.getY:()D
140: d2f
141: invokespecial #96                 // Method net/minecraft/world/phys/Vec2."<init>":(FF)V
144: astore_3
145: goto          150
148: iconst_m1
149: ireturn
150: aload_3
151: invokestatic  #103                // Method getHitSlot:(Lnet/minecraft/world/phys/Vec2;)I
154: ireturn
```

## getSnapshotInventory()Lorg/bukkit/inventory/ChiseledBookshelfInventory;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftChiseledBookshelf`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftChiseledBookshelf.java`
- 부르는 NMS 메서드: 없음

```
0: new           #48                 // class org/bukkit/craftbukkit/inventory/CraftInventoryChiseledBookshelf
3: dup
4: aload_0
5: invokevirtual #34                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
8: checkcast     #36                 // class net/minecraft/world/level/block/entity/ChiseledBookShelfBlockEntity
11: invokespecial #51                 // Method org/bukkit/craftbukkit/inventory/CraftInventoryChiseledBookshelf."<init>":(Lnet/minecraft/world/level/block/entity/ChiseledBookShelfBlockEntity;)V
14: areturn
```

## setLastInteractedSlot(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftChiseledBookshelf`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftChiseledBookshelf.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #34                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #36                 // class net/minecraft/world/level/block/entity/ChiseledBookShelfBlockEntity
7: iload_1
8: putfield      #44                 // Field net/minecraft/world/level/block/entity/ChiseledBookShelfBlockEntity.lastInteractedSlot:I
11: return
```

