# org.bukkit.inventory.Inventory

빠진 추상 멤버 3개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## close()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.inventory.CraftInventory`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/inventory/CraftInventory.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/Container.getViewers()Ljava/util/List;` — 구현

```
0: aload_0
1: getfield      #42                 // Field inventory:Lnet/minecraft/world/Container;
4: invokeinterface #265,  1          // InterfaceMethod net/minecraft/world/Container.getViewers:()Ljava/util/List;
9: invokeinterface #85,  1           // InterfaceMethod java/util/List.size:()I
14: istore_1
15: aload_0
16: getfield      #42                 // Field inventory:Lnet/minecraft/world/Container;
19: invokeinterface #265,  1          // InterfaceMethod net/minecraft/world/Container.getViewers:()Ljava/util/List;
24: invokestatic  #271                // Method com/google/common/collect/Lists.newArrayList:(Ljava/lang/Iterable;)Ljava/util/ArrayList;
27: invokedynamic #292,  0            // InvokeDynamic #0:accept:()Ljava/util/function/Consumer;
32: invokevirtual #298                // Method java/util/ArrayList.forEach:(Ljava/util/function/Consumer;)V
35: iload_1
36: ireturn
```

## iterator(I)Ljava/util/ListIterator;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.inventory.CraftInventory`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/inventory/CraftInventory.java`
- 부르는 NMS 메서드: 없음

```
0: iload_1
1: ifge          13
4: iload_1
5: aload_0
6: invokevirtual #116                // Method getSize:()I
9: iconst_1
10: iadd
11: iadd
12: istore_1
13: new           #304                // class org/bukkit/craftbukkit/inventory/InventoryIterator
16: dup
17: aload_0
18: iload_1
19: invokespecial #312                // Method org/bukkit/craftbukkit/inventory/InventoryIterator."<init>":(Lorg/bukkit/inventory/Inventory;I)V
22: areturn
```

## setMaxStackSize(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.inventory.CraftInventory`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/inventory/CraftInventory.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/Container.setMaxStackSize(I)V` — 구현

```
0: aload_0
1: getfield      #42                 // Field inventory:Lnet/minecraft/world/Container;
4: iload_1
5: invokeinterface #479,  2          // InterfaceMethod net/minecraft/world/Container.setMaxStackSize:(I)V
10: return
```

