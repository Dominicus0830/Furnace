# org.bukkit.block.Campfire

빠진 추상 멤버 12개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getCookTime(I)I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCampfire`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCampfire.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #34                 // class net/minecraft/world/level/block/entity/CampfireBlockEntity
7: getfield      #84                 // Field net/minecraft/world/level/block/entity/CampfireBlockEntity.cookingProgress:[I
10: iload_1
11: iaload
12: ireturn
```

## getCookTimeTotal(I)I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCampfire`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCampfire.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #34                 // class net/minecraft/world/level/block/entity/CampfireBlockEntity
7: getfield      #91                 // Field net/minecraft/world/level/block/entity/CampfireBlockEntity.cookingTime:[I
10: iload_1
11: iaload
12: ireturn
```

## getItem(I)Lorg/bukkit/inventory/ItemStack;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCampfire`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCampfire.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/CampfireBlockEntity.getItems()Lnet/minecraft/core/NonNullList;` — 없음
  - `net/minecraft/core/NonNullList.get(I)Ljava/lang/Object;` — 구현
  - `net/minecraft/world/item/ItemStack.isEmpty()Z` — 구현

```
0: aload_0
1: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #34                 // class net/minecraft/world/level/block/entity/CampfireBlockEntity
7: invokevirtual #38                 // Method net/minecraft/world/level/block/entity/CampfireBlockEntity.getItems:()Lnet/minecraft/core/NonNullList;
10: iload_1
11: invokevirtual #49                 // Method net/minecraft/core/NonNullList.get:(I)Ljava/lang/Object;
14: checkcast     #51                 // class net/minecraft/world/item/ItemStack
17: astore_2
18: aload_2
19: invokevirtual #55                 // Method net/minecraft/world/item/ItemStack.isEmpty:()Z
22: ifeq          29
25: aconst_null
26: goto          33
29: aload_2
30: invokestatic  #61                 // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asCraftMirror:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/craftbukkit/inventory/CraftItemStack;
33: areturn
```

## getSize()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCampfire`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCampfire.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/CampfireBlockEntity.getItems()Lnet/minecraft/core/NonNullList;` — 없음
  - `net/minecraft/core/NonNullList.size()I` — 구현

```
0: aload_0
1: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #34                 // class net/minecraft/world/level/block/entity/CampfireBlockEntity
7: invokevirtual #38                 // Method net/minecraft/world/level/block/entity/CampfireBlockEntity.getItems:()Lnet/minecraft/core/NonNullList;
10: invokevirtual #43                 // Method net/minecraft/core/NonNullList.size:()I
13: ireturn
```

## isCookingDisabled(I)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCampfire`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCampfire.java`
- 부르는 NMS 메서드: 없음

```
0: iconst_m1
1: iload_1
2: if_icmpge     14
5: iload_1
6: iconst_4
7: if_icmpge     14
10: iconst_1
11: goto          15
14: iconst_0
15: ldc           #112                // String Slot index must be between 0 (incl) to 3 (incl)
17: invokestatic  #118                // Method org/apache/commons/lang/Validate.isTrue:(ZLjava/lang/String;)V
20: aload_0
21: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
24: checkcast     #34                 // class net/minecraft/world/level/block/entity/CampfireBlockEntity
27: getfield      #103                // Field net/minecraft/world/level/block/entity/CampfireBlockEntity.stopCooking:[Z
30: iload_1
31: baload
32: ireturn
```

## setCookTime(II)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCampfire`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCampfire.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #34                 // class net/minecraft/world/level/block/entity/CampfireBlockEntity
7: getfield      #84                 // Field net/minecraft/world/level/block/entity/CampfireBlockEntity.cookingProgress:[I
10: iload_1
11: iload_2
12: iastore
13: return
```

## setCookTimeTotal(II)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCampfire`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCampfire.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #34                 // class net/minecraft/world/level/block/entity/CampfireBlockEntity
7: getfield      #91                 // Field net/minecraft/world/level/block/entity/CampfireBlockEntity.cookingTime:[I
10: iload_1
11: iload_2
12: iastore
13: return
```

## setItem(ILorg/bukkit/inventory/ItemStack;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCampfire`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCampfire.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/CampfireBlockEntity.getItems()Lnet/minecraft/core/NonNullList;` — 없음
  - `net/minecraft/core/NonNullList.set(ILjava/lang/Object;)Ljava/lang/Object;` — 구현

```
0: aload_0
1: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #34                 // class net/minecraft/world/level/block/entity/CampfireBlockEntity
7: invokevirtual #38                 // Method net/minecraft/world/level/block/entity/CampfireBlockEntity.getItems:()Lnet/minecraft/core/NonNullList;
10: iload_1
11: aload_2
12: invokestatic  #73                 // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
15: invokevirtual #77                 // Method net/minecraft/core/NonNullList.set:(ILjava/lang/Object;)Ljava/lang/Object;
18: pop
19: return
```

## startCooking()V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCampfire`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCampfire.java`
- 부르는 NMS 메서드: 없음

```
0: iconst_0
1: istore_1
2: iload_1
3: aload_0
4: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
7: checkcast     #34                 // class net/minecraft/world/level/block/entity/CampfireBlockEntity
10: getfield      #103                // Field net/minecraft/world/level/block/entity/CampfireBlockEntity.stopCooking:[Z
13: arraylength
14: if_icmpge     29
17: aload_0
18: iload_1
19: invokevirtual #110                // Method startCooking:(I)Z
22: pop
23: iinc          1, 1
26: goto          2
29: return
```

## startCooking(I)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCampfire`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCampfire.java`
- 부르는 NMS 메서드: 없음

```
0: iconst_m1
1: iload_1
2: if_icmpge     14
5: iload_1
6: iconst_4
7: if_icmpge     14
10: iconst_1
11: goto          15
14: iconst_0
15: ldc           #112                // String Slot index must be between 0 (incl) to 3 (incl)
17: invokestatic  #118                // Method org/apache/commons/lang/Validate.isTrue:(ZLjava/lang/String;)V
20: aload_0
21: iload_1
22: invokevirtual #121                // Method isCookingDisabled:(I)Z
25: istore_2
26: aload_0
27: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
30: checkcast     #34                 // class net/minecraft/world/level/block/entity/CampfireBlockEntity
33: getfield      #103                // Field net/minecraft/world/level/block/entity/CampfireBlockEntity.stopCooking:[Z
36: iload_1
37: iconst_0
38: bastore
39: iload_2
40: ireturn
```

## stopCooking()V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCampfire`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCampfire.java`
- 부르는 NMS 메서드: 없음

```
0: iconst_0
1: istore_1
2: iload_1
3: aload_0
4: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
7: checkcast     #34                 // class net/minecraft/world/level/block/entity/CampfireBlockEntity
10: getfield      #103                // Field net/minecraft/world/level/block/entity/CampfireBlockEntity.stopCooking:[Z
13: arraylength
14: if_icmpge     29
17: aload_0
18: iload_1
19: invokevirtual #106                // Method stopCooking:(I)Z
22: pop
23: iinc          1, 1
26: goto          2
29: return
```

## stopCooking(I)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftCampfire`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftCampfire.java`
- 부르는 NMS 메서드: 없음

```
0: iconst_m1
1: iload_1
2: if_icmpge     14
5: iload_1
6: iconst_4
7: if_icmpge     14
10: iconst_1
11: goto          15
14: iconst_0
15: ldc           #112                // String Slot index must be between 0 (incl) to 3 (incl)
17: invokestatic  #118                // Method org/apache/commons/lang/Validate.isTrue:(ZLjava/lang/String;)V
20: aload_0
21: iload_1
22: invokevirtual #121                // Method isCookingDisabled:(I)Z
25: istore_2
26: aload_0
27: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
30: checkcast     #34                 // class net/minecraft/world/level/block/entity/CampfireBlockEntity
33: getfield      #103                // Field net/minecraft/world/level/block/entity/CampfireBlockEntity.stopCooking:[Z
36: iload_1
37: iconst_1
38: bastore
39: iload_2
40: ireturn
```

