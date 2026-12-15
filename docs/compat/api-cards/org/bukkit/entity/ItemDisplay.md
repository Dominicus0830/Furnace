# org.bukkit.entity.ItemDisplay

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getItemDisplayTransform()Lorg/bukkit/entity/ItemDisplay$ItemDisplayTransform;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItemDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItemDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display$ItemDisplay.getItemTransform()Lnet/minecraft/world/item/ItemDisplayContext;` — 없음
  - `net/minecraft/world/item/ItemDisplayContext.ordinal()I` — 클래스 없음

```
0: invokestatic  #65                 // Method org/bukkit/entity/ItemDisplay$ItemDisplayTransform.values:()[Lorg/bukkit/entity/ItemDisplay$ItemDisplayTransform;
3: aload_0
4: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/Display$ItemDisplay;
7: invokevirtual #69                 // Method net/minecraft/world/entity/Display$ItemDisplay.getItemTransform:()Lnet/minecraft/world/item/ItemDisplayContext;
10: invokevirtual #75                 // Method net/minecraft/world/item/ItemDisplayContext.ordinal:()I
13: aaload
14: areturn
```

## getItemStack()Lorg/bukkit/inventory/ItemStack;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItemDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItemDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display$ItemDisplay.getItemStack()Lnet/minecraft/world/item/ItemStack;` — 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/Display$ItemDisplay;
4: invokevirtual #42                 // Method net/minecraft/world/entity/Display$ItemDisplay.getItemStack:()Lnet/minecraft/world/item/ItemStack;
7: invokestatic  #48                 // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asBukkitCopy:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/inventory/ItemStack;
10: areturn
```

## setItemDisplayTransform(Lorg/bukkit/entity/ItemDisplay$ItemDisplayTransform;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItemDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItemDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display$ItemDisplay.setItemTransform(Lnet/minecraft/world/item/ItemDisplayContext;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #79                 // String Display cannot be null
11: invokestatic  #85                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/Display$ItemDisplay;
18: getstatic     #89                 // Field net/minecraft/world/item/ItemDisplayContext.BY_ID:Ljava/util/function/IntFunction;
21: aload_1
22: invokevirtual #90                 // Method org/bukkit/entity/ItemDisplay$ItemDisplayTransform.ordinal:()I
25: invokeinterface #96,  2           // InterfaceMethod java/util/function/IntFunction.apply:(I)Ljava/lang/Object;
30: checkcast     #71                 // class net/minecraft/world/item/ItemDisplayContext
33: invokevirtual #100                // Method net/minecraft/world/entity/Display$ItemDisplay.setItemTransform:(Lnet/minecraft/world/item/ItemDisplayContext;)V
36: return
```

## setItemStack(Lorg/bukkit/inventory/ItemStack;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItemDisplay`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItemDisplay.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Display$ItemDisplay.setItemStack(Lnet/minecraft/world/item/ItemStack;)V` — 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/Display$ItemDisplay;
4: aload_1
5: invokestatic  #54                 // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
8: invokevirtual #57                 // Method net/minecraft/world/entity/Display$ItemDisplay.setItemStack:(Lnet/minecraft/world/item/ItemStack;)V
11: return
```

